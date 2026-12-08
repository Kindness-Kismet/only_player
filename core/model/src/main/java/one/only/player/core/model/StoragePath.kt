package one.only.player.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// 外部存储上的媒体路径。该挂载点大小写不敏感，故比较按大小写归一，value 保留真实写法供访问与展示。
// 不可用于 /data 等大小写敏感的挂载点
@Serializable(with = StoragePathSerializer::class)
class StoragePath private constructor(val value: String) : Comparable<StoragePath> {

    // 只折叠 ASCII：各文件系统折叠规则的公共子集，不会把非 ASCII 的不同文件判成同一个
    private val comparisonKey: String = foldAsciiString(value)

    val name: String get() = value.substringAfterLast(SEPARATOR)

    val parent: StoragePath?
        get() {
            if (isRoot) return null
            val lastSlash = value.lastIndexOf(SEPARATOR)
            if (lastSlash <= 0) return ROOT
            return StoragePath(value.substring(0, lastSlash))
        }

    // 文件系统根，不对应任何可浏览的媒体目录
    val isRoot: Boolean get() = comparisonKey == ROOT_VALUE

    // 按分隔符对齐，避免 /a/bc 被当成在 /a/b 之下
    fun isInside(directory: StoragePath): Boolean {
        val dirKey = directory.comparisonKey
        if (dirKey.isEmpty()) return false
        if (comparisonKey == dirKey) return true
        if (dirKey == ROOT_VALUE) return comparisonKey.startsWith(SEPARATOR)

        return comparisonKey.length > dirKey.length &&
            comparisonKey[dirKey.length] == SEPARATOR &&
            comparisonKey.startsWith(dirKey)
    }

    override fun equals(other: Any?): Boolean = this === other || (other is StoragePath && comparisonKey == other.comparisonKey)

    override fun hashCode(): Int = comparisonKey.hashCode()

    override fun compareTo(other: StoragePath): Int = comparisonKey.compareTo(other.comparisonKey)

    override fun toString(): String = value

    companion object {
        const val SEPARATOR = '/'
        private const val ROOT_VALUE = "/"
        private val ROOT = StoragePath(ROOT_VALUE)
        private val REDUNDANT_SEPARATORS = Regex("$SEPARATOR{2,}")

        fun of(raw: String): StoragePath {
            val normalized = raw.normalized()
            return if (normalized == ROOT_VALUE) ROOT else StoragePath(normalized)
        }

        // 与路径比较共用折叠规则，供按名匹配单级目录或文件时复用
        fun namesEqual(first: String, second: String): Boolean {
            if (first.length != second.length) return false

            for (index in first.indices) {
                if (first[index].foldAscii() != second[index].foldAscii()) return false
            }
            return true
        }

        private fun Char.foldAscii(): Char = if (this in 'A'..'Z') (code + ASCII_CASE_DELTA).toChar() else this

        private fun foldAsciiString(source: String): String {
            var firstUpperIndex = -1
            for (index in source.indices) {
                if (source[index] in 'A'..'Z') {
                    firstUpperIndex = index
                    break
                }
            }
            if (firstUpperIndex < 0) return source

            return buildString(source.length) {
                append(source, 0, firstUpperIndex)
                for (index in firstUpperIndex until source.length) {
                    append(source[index].foldAscii())
                }
            }
        }

        private fun String.normalized(): String {
            if (indexOf('\\') < 0 && !contains("//")) {
                if (length <= 1 || last() != SEPARATOR) return this
                val trimmed = trimEnd(SEPARATOR)
                return trimmed.ifEmpty { ROOT_VALUE }
            }
            val unified = replace('\\', SEPARATOR).replace(REDUNDANT_SEPARATORS, ROOT_VALUE)
            return unified.takeIf { it.length <= 1 } ?: unified.trimEnd(SEPARATOR)
        }

        private const val ASCII_CASE_DELTA = 'a'.code - 'A'.code
    }
}

internal object StoragePathSerializer : KSerializer<StoragePath> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("StoragePath", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: StoragePath) = encoder.encodeString(value.value)

    override fun deserialize(decoder: Decoder): StoragePath = StoragePath.of(decoder.decodeString())
}
