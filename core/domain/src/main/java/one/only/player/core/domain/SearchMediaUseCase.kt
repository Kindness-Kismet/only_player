package one.only.player.core.domain

import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Folder
import one.only.player.core.model.MediaQuickSettingsOverrides
import one.only.player.core.model.Sort
import one.only.player.core.model.StoragePath
import one.only.player.core.model.Video
import one.only.player.core.model.resolveSort

data class SearchResults(
    val folders: List<Folder> = emptyList(),
    val videos: List<Video> = emptyList(),
) {
    val isEmpty: Boolean
        get() = folders.isEmpty() && videos.isEmpty()

    val totalCount: Int
        get() = folders.size + videos.size
}

fun SearchResults.asRootFolder(): Folder = Folder.rootFolder.copy(
    mediaList = videos,
    folderList = folders,
)

class SearchMediaUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(query: String): Flow<SearchResults> {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) {
            return flowOf(SearchResults())
        }

        return combine(
            mediaRepository.getFoldersFlow(),
            mediaRepository.getVideosFlow(),
            preferencesRepository.applicationPreferences.distinctUntilChangedBy {
                SearchPreferencesKey(
                    excludeFolders = it.excludeFolders,
                    isRecycleBinEnabled = it.isRecycleBinEnabled,
                    sortBy = it.sortBy,
                    sortOrder = it.sortOrder,
                    directoryQuickSettings = it.directoryQuickSettings,
                )
            },
        ) { folders, videos, preferences ->
            searchMedia(
                folders = folders,
                videos = videos,
                preferences = preferences,
                query = normalizedQuery,
            )
        }.flowOn(defaultDispatcher)
    }

    operator fun invoke(queryFlow: Flow<String>): Flow<SearchResults> = combine(
        queryFlow,
        mediaRepository.getFoldersFlow(),
        mediaRepository.getVideosFlow(),
        preferencesRepository.applicationPreferences.distinctUntilChangedBy {
            SearchPreferencesKey(
                excludeFolders = it.excludeFolders,
                isRecycleBinEnabled = it.isRecycleBinEnabled,
                sortBy = it.sortBy,
                sortOrder = it.sortOrder,
                directoryQuickSettings = it.directoryQuickSettings,
            )
        },
    ) { query, folders, videos, preferences ->
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) {
            SearchResults()
        } else {
            searchMedia(
                folders = folders,
                videos = videos,
                preferences = preferences,
                query = normalizedQuery,
            )
        }
    }.flowOn(defaultDispatcher)

    private fun searchMedia(
        folders: List<Folder>,
        videos: List<Video>,
        preferences: ApplicationPreferences,
        query: String,
    ): SearchResults {
        val searchMatcher = SearchMatcher(query)
        val hasExclusions = preferences.excludeFolders.isNotEmpty()
        val isRecycleBinEnabled = preferences.isRecycleBinEnabled
        val scoredFolders = ArrayList<Pair<Folder, Int>>()
        val scoredVideos = ArrayList<Pair<Video, Int>>()

        // 按 StoragePath 聚合可见视频，避免目录与视频父路径大小写不同导致 Room 关系漏挂。
        val visibleVideosByParent = HashMap<StoragePath, MutableList<Video>>(folders.size)
        for (video in videos) {
            if (isRecycleBinEnabled && video.isInRecycleBin) continue
            val parentStoragePath = StoragePath.of(video.parentPath)
            if (hasExclusions && preferences.isPathExcluded(parentStoragePath)) continue

            visibleVideosByParent.getOrPut(parentStoragePath) { ArrayList() }.add(video)
            val videoScore = searchMatcher.calculateScore(video.nameWithExtension, video.path)
            if (videoScore > 0) {
                scoredVideos.add(video to videoScore)
            }
        }

        for (folder in folders) {
            val folderStoragePath = StoragePath.of(folder.path)
            if (hasExclusions && preferences.isPathExcluded(folderStoragePath)) continue

            val visibleMedia = visibleVideosByParent[folderStoragePath] ?: continue
            val folderScore = searchMatcher.calculateScore(folder.name, folder.path)
            if (folderScore > 0) {
                val folderVideoComparator = preferences.resolveSort(folderStoragePath).videoComparator()
                val sortedFolderMedia = visibleMedia.sortedWith(folderVideoComparator)
                scoredFolders.add(folder.copy(mediaList = sortedFolderMedia) to folderScore)
            }
        }

        val defaultSort = preferences.resolveSort()
        val folderTieBreaker = defaultSort.folderComparator()
        val videoTieBreaker = defaultSort.videoComparator()
        scoredFolders.sortWith(
            compareByDescending<Pair<Folder, Int>> { it.second }
                .thenComparator { first, second -> folderTieBreaker.compare(first.first, second.first) },
        )
        scoredVideos.sortWith(
            compareByDescending<Pair<Video, Int>> { it.second }
                .thenComparator { first, second -> videoTieBreaker.compare(first.first, second.first) },
        )

        return SearchResults(
            folders = scoredFolders.map { it.first },
            videos = scoredVideos.map { it.first },
        )
    }

    private data class SearchPreferencesKey(
        val excludeFolders: List<StoragePath>,
        val isRecycleBinEnabled: Boolean,
        val sortBy: Sort.By,
        val sortOrder: Sort.Order,
        val directoryQuickSettings: Map<StoragePath, MediaQuickSettingsOverrides>,
    )
}

internal class SearchMatcher(query: String) {
    private val queryLower = query.lowercase()
    private val queryWords = splitWords(queryLower)

    fun calculateScore(first: String, second: String): Int {
        val firstScore = calculateTextScore(first.lowercase())
        val secondScore = calculateTextScore(second.lowercase())
        return maxOf(firstScore, secondScore)
    }

    private fun calculateTextScore(textLower: String): Int {
        val exactIndex = textLower.indexOf(queryLower)
        if (exactIndex >= 0) {
            val wordBoundaryBonus = if (isWordBoundaryAt(textLower, exactIndex)) 50 else 0
            val startBonus = if (exactIndex == 0) 30 else 0
            return 1000 + wordBoundaryBonus + startBonus
        }

        if (queryWords.size <= 1) {
            return 0
        }

        if (matchesWordsInOrder(textLower)) {
            return 500
        }

        var boundaryMatches = 0
        for (word in queryWords) {
            val index = textLower.indexOf(word)
            if (index < 0) return 0
            if (isWordBoundaryAt(textLower, index)) {
                boundaryMatches++
            }
        }
        return 200 + (boundaryMatches * 20)
    }

    private fun matchesWordsInOrder(textLower: String): Boolean {
        var searchFrom = 0
        for (word in queryWords) {
            val matchIndex = textLower.indexOf(word, startIndex = searchFrom)
            if (matchIndex < 0) return false
            searchFrom = matchIndex + word.length
        }
        return true
    }

    private fun isWordBoundaryAt(text: String, index: Int): Boolean = index == 0 || text[index - 1].isWordBoundary()

    private fun Char.isWordBoundary(): Boolean = when (this) {
        ' ', '_', '-', '.', '/', '\\', '[', ']', '(', ')' -> true
        else -> false
    }

    private companion object {
        fun splitWords(source: String): List<String> {
            val words = ArrayList<String>(4)
            var wordStart = -1
            for (index in source.indices) {
                if (source[index].isWhitespace()) {
                    if (wordStart >= 0) {
                        words.add(source.substring(wordStart, index))
                        wordStart = -1
                    }
                } else if (wordStart < 0) {
                    wordStart = index
                }
            }
            if (wordStart >= 0) {
                words.add(source.substring(wordStart))
            }
            return words
        }
    }
}
