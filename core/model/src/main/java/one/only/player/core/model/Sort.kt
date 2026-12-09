package one.only.player.core.model

import kotlin.comparisons.reversed as kotlinReversed

data class Sort(
    val by: By,
    val order: Order,
) {
    enum class By {
        TITLE,
        LENGTH,
        PATH,
        SIZE,
        DATE,
    }

    enum class Order {
        ASCENDING,
        DESCENDING,
    }

    fun videoComparator(): Comparator<Video> {
        val comparator = when (by) {
            By.TITLE -> VIDEO_TITLE_COMPARATOR
            By.LENGTH -> VIDEO_LENGTH_COMPARATOR
            By.PATH -> VIDEO_PATH_COMPARATOR
            By.SIZE -> VIDEO_SIZE_COMPARATOR
            By.DATE -> VIDEO_DATE_COMPARATOR
        }

        return when (order) {
            Order.ASCENDING -> comparator
            Order.DESCENDING -> comparator.reversedCompat()
        }
    }

    fun folderComparator(): Comparator<Folder> {
        val comparator = when (by) {
            By.TITLE -> FOLDER_NAME_COMPARATOR
            By.LENGTH -> FOLDER_LENGTH_COMPARATOR
            By.PATH -> FOLDER_PATH_COMPARATOR
            By.SIZE -> FOLDER_SIZE_COMPARATOR
            By.DATE -> FOLDER_DATE_COMPARATOR
        }

        return when (order) {
            Order.ASCENDING -> comparator
            Order.DESCENDING -> comparator.reversedCompat()
        }
    }

    fun remoteFileComparator(): Comparator<RemoteFile> {
        val orderedNameComparator = when (order) {
            Order.ASCENDING -> REMOTE_FILE_NAME_COMPARATOR
            Order.DESCENDING -> REMOTE_FILE_NAME_COMPARATOR_DESC
        }
        val metadataComparator = when (order) {
            Order.ASCENDING -> LONG_NULLS_LAST_ASC
            Order.DESCENDING -> LONG_NULLS_LAST_DESC
        }
        val comparator = when (by) {
            By.TITLE,
            By.LENGTH,
            -> orderedNameComparator
            By.PATH -> when (order) {
                Order.ASCENDING -> REMOTE_FILE_PATH_COMPARATOR
                Order.DESCENDING -> REMOTE_FILE_PATH_COMPARATOR_DESC
            }
            // 目录大小不代表媒体总大小；未知元数据在两个方向都排在同类末尾。
            By.SIZE -> compareBy<RemoteFile, Long?>(metadataComparator) { if (it.isDirectory) null else it.size }
                .then(orderedNameComparator)
            By.DATE -> compareBy<RemoteFile, Long?>(metadataComparator) { it.lastModifiedMs }
                .then(orderedNameComparator)
        }
        return REMOTE_DIRECTORY_FIRST_COMPARATOR.then(comparator)
    }

    companion object {
        // 原地分段自然比较，避免每次比较产生 lowercase 和 StringBuilder 分配。
        internal fun naturalCompareIgnoreCase(str1: String, str2: String): Int {
            var str1Marker = 0
            var str2Marker = 0
            val str1Length = str1.length
            val str2Length = str2.length

            while (str1Marker < str1Length && str2Marker < str2Length) {
                val c1 = str1[str1Marker]
                val c2 = str2[str2Marker]
                val isDigit1 = c1.isDigit()
                val isDigit2 = c2.isDigit()

                val end1 = findChunkEnd(str1, str1Length, str1Marker, isDigit1)
                val end2 = findChunkEnd(str2, str2Length, str2Marker, isDigit2)
                val len1 = end1 - str1Marker
                val len2 = end2 - str2Marker

                val result = if (isDigit1 && isDigit2) {
                    compareDigitChunks(str1, str1Marker, len1, str2, str2Marker, len2)
                } else {
                    compareTextChunksIgnoreCase(str1, str1Marker, len1, str2, str2Marker, len2)
                }
                if (result != 0) return result

                str1Marker = end1
                str2Marker = end2
            }

            return str1Length - str2Length
        }

        private fun findChunkEnd(
            source: String,
            length: Int,
            start: Int,
            isDigitChunk: Boolean,
        ): Int {
            var current = start + 1
            while (current < length && source[current].isDigit() == isDigitChunk) {
                current++
            }
            return current
        }

        private fun compareDigitChunks(
            str1: String,
            start1: Int,
            len1: Int,
            str2: String,
            start2: Int,
            len2: Int,
        ): Int {
            if (len1 != len2) return len1 - len2
            for (offset in 0 until len1) {
                val diff = str1[start1 + offset] - str2[start2 + offset]
                if (diff != 0) return diff
            }
            return 0
        }

        private fun compareTextChunksIgnoreCase(
            str1: String,
            start1: Int,
            len1: Int,
            str2: String,
            start2: Int,
            len2: Int,
        ): Int {
            val minLen = minOf(len1, len2)
            for (offset in 0 until minLen) {
                val diff = str1[start1 + offset].lowercaseChar() - str2[start2 + offset].lowercaseChar()
                if (diff != 0) return diff
            }
            return len1 - len2
        }

        private val VIDEO_TITLE_COMPARATOR = Comparator<Video> { video1, video2 ->
            naturalCompareIgnoreCase(video1.displayName, video2.displayName)
        }
        private val VIDEO_PATH_COMPARATOR = Comparator<Video> { video1, video2 ->
            naturalCompareIgnoreCase(video1.path, video2.path)
        }
        private val VIDEO_LENGTH_COMPARATOR = compareBy<Video> { it.duration }.then(VIDEO_TITLE_COMPARATOR)
        private val VIDEO_SIZE_COMPARATOR = compareBy<Video> { it.size }.then(VIDEO_TITLE_COMPARATOR)
        private val VIDEO_DATE_COMPARATOR = compareBy<Video> { it.dateModified }.then(VIDEO_TITLE_COMPARATOR)

        private val FOLDER_NAME_COMPARATOR = Comparator<Folder> { folder1, folder2 ->
            naturalCompareIgnoreCase(folder1.name, folder2.name)
        }
        private val FOLDER_PATH_COMPARATOR = Comparator<Folder> { folder1, folder2 ->
            naturalCompareIgnoreCase(folder1.path, folder2.path)
        }
        private val FOLDER_LENGTH_COMPARATOR = compareBy<Folder> { it.mediaList.size }.then(FOLDER_NAME_COMPARATOR)
        private val FOLDER_SIZE_COMPARATOR = compareBy<Folder> { it.mediaSize }.then(FOLDER_NAME_COMPARATOR)
        private val FOLDER_DATE_COMPARATOR = compareBy<Folder> { it.dateModified }.then(FOLDER_NAME_COMPARATOR)

        private val REMOTE_DIRECTORY_FIRST_COMPARATOR = compareByDescending<RemoteFile> { it.isDirectory }
        private val REMOTE_FILE_PATH_COMPARATOR = Comparator<RemoteFile> { file1, file2 ->
            val natural = naturalCompareIgnoreCase(file1.path, file2.path)
            if (natural != 0) natural else file1.path.compareTo(file2.path)
        }
        private val REMOTE_FILE_PATH_COMPARATOR_DESC = REMOTE_FILE_PATH_COMPARATOR.reversedCompat()
        private val REMOTE_FILE_NAME_COMPARATOR = Comparator<RemoteFile> { file1, file2 ->
            val natural = naturalCompareIgnoreCase(file1.name, file2.name)
            if (natural != 0) natural else REMOTE_FILE_PATH_COMPARATOR.compare(file1, file2)
        }
        private val REMOTE_FILE_NAME_COMPARATOR_DESC = REMOTE_FILE_NAME_COMPARATOR.reversedCompat()
        private val LONG_NULLS_LAST_ASC = nullsLast(naturalOrder<Long>())
        private val LONG_NULLS_LAST_DESC = nullsLast(reverseOrder<Long>())
    }
}

fun <T> Comparator<T>.reversedCompat(): Comparator<T> = kotlinReversed()
