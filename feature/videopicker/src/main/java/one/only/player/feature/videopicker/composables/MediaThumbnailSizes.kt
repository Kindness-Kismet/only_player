package one.only.player.feature.videopicker.composables

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp

@Immutable
internal data class MediaThumbnailSizes(
    val folderIconSize: Dp,
    val videoThumbnailWidth: Dp,
)

// 临时尺寸只作用于当前主页，其他页面沿用原有缩略图尺寸。
internal val LocalMediaThumbnailSizes = staticCompositionLocalOf<MediaThumbnailSizes?> { null }
