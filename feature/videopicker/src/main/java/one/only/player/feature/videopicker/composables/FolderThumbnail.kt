package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.symbol.toImageVector

// 圆角底板为正方形，列表布局左右留出间距避免紧贴边缘
private val PlateSize = 65.dp
private val PlateHorizontalPadding = 15.dp
private val PlateShape = RoundedCornerShape(percent = 30)
private const val GLYPH_RATIO = 0.7f
private const val PLATE_ALPHA = 0.14f

// 列表布局的文件夹缩略图
@Composable
internal fun FolderThumbnail(
    modifier: Modifier = Modifier,
) {
    FolderPlate(
        modifier = modifier
            .padding(horizontal = PlateHorizontalPadding)
            .size(PlateSize)
            .testTag("thumbnail_folder"),
    )
}

// 网格布局的文件夹缩略图，列宽不足时等比缩小，保证底板完整显示
@Composable
internal fun FolderGridThumbnail(
    modifier: Modifier = Modifier,
) {
    FolderPlate(
        modifier = modifier
            .widthIn(max = PlateSize)
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("thumbnail_folder"),
    )
}

@Composable
private fun FolderPlate(
    modifier: Modifier,
) {
    val primary = rememberAppColors().primary

    Box(
        modifier = modifier
            .clip(PlateShape)
            .background(primary.copy(alpha = PLATE_ALPHA)),
    ) {
        // 文件夹图标按模式取源：MIUIX 用官方符号，COUI 用 Lucide，M3 用 Material 自带 Folder
        when (LocalDesignSystem.current) {
            DesignSystem.COUI -> AppIcon(
                painter = painterResource(com.composables.icons.lucide.R.drawable.lucide_ic_folder),
                contentDescription = null,
                tint = primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(GLYPH_RATIO),
            )
            DesignSystem.MATERIAL3 -> AppIcon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(GLYPH_RATIO),
            )
            DesignSystem.MIUIX -> {
                val folderVector = remember { MiuixIcons.Symbol.FolderFill.toImageVector() }
                AppIcon(
                    imageVector = folderVector,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(GLYPH_RATIO),
                )
            }
        }
    }
}
