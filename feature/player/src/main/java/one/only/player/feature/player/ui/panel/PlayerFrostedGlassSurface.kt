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
import one.only.player.feature.player.service.effects.isDolbyVisionVideoFormat
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur

// 播放器视频层的共享 Backdrop，供悬浮面板、副岛与居中播控按钮实时模糊采样。
internal val LocalPlayerBackdrop = compositionLocalOf<Backdrop?> { null }

private const val PANEL_SURFACE_BLUR_RADIUS = 25f
private const val CONTROL_PRIMARY_BLUR_RADIUS = 20f
private const val CONTROL_SECONDARY_BLUR_RADIUS = 16f
private const val CONTROL_GLASS_BLUR_RADIUS = 12f
private const val CONTROL_PILL_BLUR_RADIUS = 14f

// 优先取当前选中视频轨，避免多轨容器误读封面轨或漏判兼容回退的杜比视界轨。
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

// 仅在检测到 DRM 或 HDR（PQ/HLG）轨时避开 TextureView；普通 SDR 视频直接启用实时模糊采样，避免起播重建画面。
@OptIn(UnstableApi::class)
internal fun Player.canUseFrostedBackdrop(): Boolean {
    if (currentMediaItem?.localConfiguration?.drmConfiguration != null) return false

    val videoFormat = activeVideoTrackFormat() ?: return true
    if (videoFormat.drmInitData != null) return false
    return !videoFormat.isHdrOrDolbyVisionFormat()
}

// HDR（PQ/HLG/BT.2020）与杜比视界（含 P5/P7/P8）必须走 SurfaceView 原生链路，TextureView 会导致偏色。
// 杜比视界按 MIME 判断，不依赖封装层是否提供 colorInfo。
@OptIn(UnstableApi::class)
internal fun Format.isHdrOrDolbyVisionFormat(): Boolean {
    if (isDolbyVisionVideoFormat()) return true

    val info = colorInfo ?: return false
    return info.colorTransfer == C.COLOR_TRANSFER_ST2084 ||
        info.colorTransfer == C.COLOR_TRANSFER_HLG ||
        info.colorSpace == C.COLOR_SPACE_BT2020
}

// 复用底栏/顶栏 surfaceBlur 同款算法（blurRadius=25f、默认抗条带微噪点、着色器内 SrcOver 混色），外加四边等宽 1dp 边框。
@Composable
internal fun Modifier.playerFrostedPanelSurface(
    tokens: PlayerPanelTokens,
    shape: Shape,
): Modifier {
    val backdrop = LocalPlayerBackdrop.current
    val baseModifier = if (backdrop != null) {
        this.textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = PANEL_SURFACE_BLUR_RADIUS,
            colors = BlurDefaults.blurColors(
                blendColors = listOf(
                    BlendColorEntry(color = tokens.containerColor),
                ),
            ),
        )
    } else {
        this
            .clip(shape)
            .background(tokens.containerFallbackColor)
    }
    return baseModifier
        .clip(shape)
        .border(1.dp, tokens.containerBorderColor, shape)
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
        // 透明控件仍需按目标形状裁切，避免点击水波纹呈现直角矩形。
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
