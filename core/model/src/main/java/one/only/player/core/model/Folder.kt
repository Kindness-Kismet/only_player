package one.only.player.core.model

import java.io.Serializable

data class Folder(
    val name: String,
    val path: String,
    val dateModified: Long,
    val parentPath: String? = null,
    val mediaList: List<Video> = emptyList(),
    val folderList: List<Folder> = emptyList(),
) : Serializable {

    val mediaSize: Long = mediaList.sumOf { it.size } + folderList.sumOf { it.mediaSize }
    val recentlyPlayedVideo: Video? = resolveRecentlyPlayedVideo(mediaList, folderList)
    val firstVideo: Video? = mediaList.firstOrNull() ?: folderList.firstNotNullOfOrNull { it.firstVideo }

    @Transient
    @Volatile
    private var cachedAllMediaList: List<Video>? = null

    val allMediaList: List<Video>
        get() {
            if (folderList.isEmpty()) return mediaList
            cachedAllMediaList?.let { return it }
            val flattened = ArrayList<Video>(countAllMedia())
            collectAllMediaInto(flattened)
            cachedAllMediaList = flattened
            return flattened
        }

    fun isRecentlyPlayedVideo(video: Video?): Boolean {
        if (recentlyPlayedVideo == null) return false
        if (video == null) return false
        return video.path == recentlyPlayedVideo.path
    }

    private fun countAllMedia(): Int {
        var total = mediaList.size
        for (child in folderList) {
            total += child.countAllMedia()
        }
        return total
    }

    private fun collectAllMediaInto(target: MutableList<Video>) {
        target.addAll(mediaList)
        for (child in folderList) {
            child.collectAllMediaInto(target)
        }
    }

    companion object {
        private const val serialVersionUID = 2L

        val rootFolder = Folder(
            name = "Root",
            path = "/",
            dateModified = System.currentTimeMillis(),
        )

        val sample = Folder(
            name = "Sample Folder",
            path = "/storage/emulated/0/Movies/Sample",
            dateModified = 2000,
        )

        private fun resolveRecentlyPlayedVideo(
            mediaList: List<Video>,
            folderList: List<Folder>,
        ): Video? {
            var latest = mediaList.recentPlayed()
            var latestTime = latest?.lastPlayedAt?.time ?: Long.MIN_VALUE
            for (child in folderList) {
                val candidate = child.recentlyPlayedVideo ?: continue
                val candidateTime = candidate.lastPlayedAt?.time ?: continue
                if (latest == null || candidateTime > latestTime) {
                    latest = candidate
                    latestTime = candidateTime
                }
            }
            return latest
        }
    }
}

// 媒体与子目录都按给定排序落位，快照缓存会拿它当文件夹页首帧，顺序必须与目录流一致
fun Folder.withSortedContent(sort: Sort): Folder = withSortedContent { sort }

fun Folder.withSortedContent(sortForDirectory: (Folder) -> Sort): Folder {
    val sort = sortForDirectory(this)
    return copy(
        mediaList = mediaList.sortedWith(sort.videoComparator()),
        folderList = folderList.map { it.withSortedContent(sortForDirectory) }.sortedWith(sort.folderComparator()),
    )
}
