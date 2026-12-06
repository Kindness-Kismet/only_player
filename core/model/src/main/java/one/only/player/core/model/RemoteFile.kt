package one.only.player.core.model

data class RemoteFile(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long? = null,
    val contentType: String = "",
    val lastModifiedMs: Long? = null,
)

fun List<RemoteFile>.sortedForCloud(
    settings: CloudQuickSettings,
    directoryPath: String,
): List<RemoteFile> = sortedWith(settings.resolveQuickSettings(directoryPath).sort.toSort().remoteFileComparator())
