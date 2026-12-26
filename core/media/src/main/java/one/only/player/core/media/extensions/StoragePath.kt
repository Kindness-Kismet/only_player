package one.only.player.core.media.extensions

import java.io.File
import one.only.player.core.model.StoragePath

// .nomedia 目录下的路径留在媒体库之外；同一批路径按父目录记忆结果，每个父目录只 stat 一次。
fun Iterable<StoragePath>.excludeNoMediaPaths(): List<StoragePath> {
    if (this is Collection && isEmpty()) return emptyList()
    val directoryNoMediaCache = HashMap<String, Boolean>()
    val result = ArrayList<StoragePath>()
    for (path in this) {
        if (!isInsideNoMediaDirectoryCached(File(path.value).parentFile, directoryNoMediaCache)) {
            result.add(path)
        }
    }
    return result
}

private fun isInsideNoMediaDirectoryCached(
    startDirectory: File?,
    cache: MutableMap<String, Boolean>,
): Boolean {
    var currentDirectory = startDirectory
    val visited = ArrayList<String>(8)
    while (currentDirectory != null) {
        val dirPath = currentDirectory.path
        cache[dirPath]?.let { cached ->
            for (path in visited) cache[path] = cached
            return cached
        }
        if (!currentDirectory.exists()) {
            for (path in visited) cache[path] = false
            return false
        }
        visited.add(dirPath)
        if (File(currentDirectory, ".nomedia").exists()) {
            for (path in visited) cache[path] = true
            return true
        }
        currentDirectory = currentDirectory.parentFile
    }
    for (path in visited) cache[path] = false
    return false
}
