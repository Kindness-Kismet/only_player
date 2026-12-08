package one.only.player.feature.videopicker.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.io.Serializable
import one.only.player.core.model.Folder
import one.only.player.core.model.Video

@Composable
fun rememberSelectionManager(): SelectionManager = rememberSaveable(saver = SelectionManager.Saver) {
    SelectionManager()
}

@Stable
class SelectionManager(
    initialSelectedVideos: Set<SelectedVideo> = emptySet(),
    initialSelectedFolders: Set<SelectedFolder> = emptySet(),
    isInitiallyInSelectionMode: Boolean = false,
) {
    private var selectedVideoMap: Map<String, SelectedVideo> by mutableStateOf(
        initialSelectedVideos.associateBy(SelectedVideo::uriString),
    )

    private var selectedFolderMap: Map<String, SelectedFolder> by mutableStateOf(
        initialSelectedFolders.associateBy(SelectedFolder::path),
    )

    val selectedVideos: Set<SelectedVideo> by derivedStateOf { selectedVideoMap.values.toSet() }

    val selectedFolders: Set<SelectedFolder> by derivedStateOf { selectedFolderMap.values.toSet() }

    var isInSelectionMode: Boolean by mutableStateOf(isInitiallyInSelectionMode)
        private set

    val allSelectedVideos: Set<SelectedVideo> by derivedStateOf {
        if (selectedFolderMap.isEmpty()) {
            selectedVideoMap.values.toSet()
        } else {
            LinkedHashSet<SelectedVideo>(selectedVideoMap.size).apply {
                addAll(selectedVideoMap.values)
                for (folder in selectedFolderMap.values) {
                    addAll(folder.mediaList)
                }
            }
        }
    }

    val isSingleVideoSelected: Boolean by derivedStateOf { selectedVideoMap.size == 1 && selectedFolderMap.isEmpty() }

    private fun hasAnySelectedVideo(): Boolean = selectedVideoMap.isNotEmpty() || selectedFolderMap.values.any { it.mediaList.isNotEmpty() }

    fun toggleFolderSelection(folder: Folder) {
        selectedFolderMap = if (folder.path in selectedFolderMap) {
            selectedFolderMap - folder.path
        } else {
            selectedFolderMap + (folder.path to folder.toSelectedFolder())
        }
        if (hasAnySelectedVideo()) {
            enterSelectionMode()
        } else {
            exitSelectionMode()
        }
    }

    fun toggleVideoSelection(video: Video) {
        selectedVideoMap = if (video.uriString in selectedVideoMap) {
            selectedVideoMap - video.uriString
        } else {
            selectedVideoMap + (video.uriString to video.toSelectedVideo())
        }
        if (hasAnySelectedVideo()) {
            enterSelectionMode()
        } else {
            exitSelectionMode()
        }
    }

    fun selectFolder(folder: Folder) {
        enterSelectionMode()
        if (folder.path !in selectedFolderMap) {
            selectedFolderMap = selectedFolderMap + (folder.path to folder.toSelectedFolder())
        }
    }

    fun selectVideo(video: Video) {
        enterSelectionMode()
        if (video.uriString !in selectedVideoMap) {
            selectedVideoMap = selectedVideoMap + (video.uriString to video.toSelectedVideo())
        }
    }

    // 一次性批量写入，避免全选时按项拷贝集合引发 O(N²) 分配。
    fun selectAll(
        folders: List<Folder>,
        videos: List<Video>,
    ) {
        if (folders.isEmpty() && videos.isEmpty()) return
        enterSelectionMode()
        if (folders.isNotEmpty()) {
            val nextFolders = LinkedHashMap<String, SelectedFolder>(selectedFolderMap.size + folders.size)
            nextFolders.putAll(selectedFolderMap)
            for (folder in folders) {
                if (folder.path !in nextFolders) {
                    nextFolders[folder.path] = folder.toSelectedFolder()
                }
            }
            selectedFolderMap = nextFolders
        }
        if (videos.isNotEmpty()) {
            val nextVideos = LinkedHashMap<String, SelectedVideo>(selectedVideoMap.size + videos.size)
            nextVideos.putAll(selectedVideoMap)
            for (video in videos) {
                if (video.uriString !in nextVideos) {
                    nextVideos[video.uriString] = video.toSelectedVideo()
                }
            }
            selectedVideoMap = nextVideos
        }
    }

    fun clearSelection() {
        selectedVideoMap = emptyMap()
        selectedFolderMap = emptyMap()
    }

    fun enterSelectionMode() {
        isInSelectionMode = true
    }

    fun exitSelectionMode() {
        isInSelectionMode = false
        selectedVideoMap = emptyMap()
        selectedFolderMap = emptyMap()
    }

    fun isFolderSelected(folder: Folder): Boolean = folder.path in selectedFolderMap

    fun isVideoSelected(video: Video): Boolean = video.uriString in selectedVideoMap

    companion object {
        @Suppress("UNCHECKED_CAST")
        val Saver = Saver<SelectionManager, Map<String, Any>>(
            save = {
                mapOf(
                    "selectedVideos" to it.selectedVideos,
                    "selectedFolders" to it.selectedFolders,
                    "isInSelectionMode" to it.isInSelectionMode,
                )
            },
            restore = {
                SelectionManager(
                    initialSelectedVideos = (it["selectedVideos"] as? Set<SelectedVideo>) ?: emptySet(),
                    initialSelectedFolders = (it["selectedFolders"] as? Set<SelectedFolder>) ?: emptySet(),
                    isInitiallyInSelectionMode = it["isInSelectionMode"] as? Boolean ?: false,
                )
            },
        )
    }
}

@Stable
data class SelectedFolder(
    val name: String,
    val path: String,
    val mediaList: List<SelectedVideo>,
) : Serializable

@Stable
data class SelectedVideo(
    val name: String,
    val nameWithExtension: String,
    val uriString: String,
    val path: String,
    val size: Long,
    val duration: Long,
) : Serializable

private fun Folder.toSelectedFolder() = SelectedFolder(
    name = name,
    path = path,
    mediaList = allMediaList.map { it.toSelectedVideo() },
)

private fun Video.toSelectedVideo() = SelectedVideo(
    name = displayName,
    nameWithExtension = nameWithExtension,
    uriString = uriString,
    path = path,
    size = size,
    duration = duration,
)
