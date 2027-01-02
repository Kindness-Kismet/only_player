package one.only.player.feature.player.ui.panel

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import one.only.player.core.model.PlayerPreferences
import one.only.player.feature.player.service.effects.isDolbyVisionVideoFormat
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur

// 播放器视频层的共享 Backdrop，供居中播控按钮等实时模糊采样。
internal val LocalPlayerBackdrop = compositionLocalOf<Backdrop?> { null }

// 顶部与左右侧指示器背景不透明度（0f..1f），由播放器设置实时下发。
internal val LocalPlayerIndicatorAlpha = compositionLocalOf {
    PlayerPreferences.DEFAULT_INDICATOR_BACKGROUND_ALPHA
}

private const val CONTROL_PRIMARY_BLUR_RADIUS = 20f
private const val CONTROL_SECONDARY_BLUR_RADIUS = 16f
private const val CONTROL_GLASS_BLUR_RADIUS = 12f
private const val CONTROL_PILL_BLUR_RADIUS = 14f

// 优先取当前选中视频轨，多轨容器据此正确区分封面轨与兼容回退的杜比视界轨。
@OptIn(UnstableApi::class)
internal fun Player.activeVideoTrackFormat(): Format? {
    val videoGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
    val selectedGroup = videoGroups.firstOrNull(Tracks.Group::isSelected)
    if (selectedGroup != null) {
        val selectedIndex = (0 until selectedGroup.length)
            .firstOrNull(selectedGroup::isTrackSelected)
            ?: 0
        return selectedGroup.getTrackFormat(selectedIndex)
    }
    return videoGroups.firstOrNull()?.getTrackFormat(0)
}

// 仅在检测到 DRM 或 HDR（PQ/HLG）轨时选用 TextureView；普通 SDR 视频直接启用实时模糊采样，起播沿用同一画面。
@OptIn(UnstableApi::class)
internal fun Player.canUseFrostedBackdrop(): Boolean {
    if (currentMediaItem?.localConfiguration?.drmConfiguration != null) return false

    val videoFormat = activeVideoTrackFormat() ?: return true
    if (videoFormat.drmInitData != null) return false
    return !videoFormat.isHdrOrDolbyVisionFormat()
}

// HDR（PQ/HLG/BT.2020）与杜比视界（含 P5/P7/P8）必须走 SurfaceView 原生链路，TextureView 会导致偏色。
// 杜比视界按 MIME 判断，colorInfo 缺失时同样成立。
@OptIn(UnstableApi::class)
internal fun Format.isHdrOrDolbyVisionFormat(): Boolean {
    if (isDolbyVisionVideoFormat()) return true

    val info = colorInfo ?: return false
    return info.colorTransfer == C.COLOR_TRANSFER_ST2084 ||
        info.colorTransfer == C.COLOR_TRANSFER_HLG ||
        info.colorSpace == C.COLOR_SPACE_BT2020
}

// 菜单面板采用 100% 不透明纯色背景（质感 1 原生层级，含 0.8 dp 柔和描边），无实时模糊以阻隔高亮视频透光。
internal fun Modifier.playerSolidPanelSurface(
    tokens: PlayerPanelTokens,
    shape: Shape,
): Modifier = this
    .clip(shape)
    .background(tokens.containerColor)
    .then(
        if (tokens.containerBorderColor != Color.Transparent) {
            Modifier.border(0.8.dp, tokens.containerBorderColor, shape)
        } else {
            Modifier
        },
    )

// 顶部与左右侧指示器采用纯半透明底色（无模糊），透明度跟随用户设置实时变化。
@Composable
internal fun Modifier.playerTranslucentIndicatorSurface(
    tokens: PlayerPanelTokens,
    shape: Shape,
): Modifier {
    val alpha = LocalPlayerIndicatorAlpha.current.coerceIn(0f, 1f)
    val fillColor = tokens.containerColor.copy(alpha = alpha)
    val baseBorder = if (tokens.isDarkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.14f)
    }
    val borderColor = if (alpha > 0.02f) baseBorder.copy(alpha = baseBorder.alpha * alpha) else Color.Transparent
    return this
        .clip(shape)
        .then(if (alpha > 0f) Modifier.background(fillColor) else Modifier)
        .then(if (borderColor != Color.Transparent) Modifier.border(0.8.dp, borderColor, shape) else Modifier)
}

// 居中播控按钮与胶囊复用同套 textureBlur 着色器内混色算法与四边等宽边框。
@Composable
internal fun Modifier.playerFrostedControlSurface(
    shape: Shape,
    containerColor: Color,
    fallbackContainerColor: Color,
    borderColor: Color,
    borderWidth: Dp = 1.dp,
    blurRadius: Float = CONTROL_PRIMARY_BLUR_RADIUS,
): Modifier {
    if (containerColor == Color.Transparent && borderColor == Color.Transparent) {
        // 透明控件仍需按目标形状裁切，点击水波纹跟随目标形状。
        return this.clip(shape)
    }
    val backdrop = LocalPlayerBackdrop.current
    val baseModifier = if (backdrop != null && containerColor != Color.Transparent) {
        this.textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            colors = BlurDefaults.blurColors(
                blendColors = listOf(
                    BlendColorEntry(color = containerColor),
                ),
            ),
        )
    } else if (fallbackContainerColor != Color.Transparent) {
        this
            .clip(shape)
            .background(fallbackContainerColor)
    } else {
        this
    }
    return baseModifier
        .clip(shape)
        .then(
            if (borderColor != Color.Transparent && borderWidth > 0.dp) {
                Modifier.border(borderWidth, borderColor, shape)
            } else {
                Modifier
            },
        )
}

internal fun controlBlurRadiusPrimary(): Float = CONTROL_PRIMARY_BLUR_RADIUS

internal fun controlBlurRadiusSecondary(): Float = CONTROL_SECONDARY_BLUR_RADIUS

internal fun controlBlurRadiusGlass(): Float = CONTROL_GLASS_BLUR_RADIUS

internal fun controlBlurRadiusPill(): Float = CONTROL_PILL_BLUR_RADIUS
