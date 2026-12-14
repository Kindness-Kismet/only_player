package one.only.player.feature.player.ui.panel

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiGlassPanelDefaults
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.shape.CouiShape
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalDesignSystem
import one.only.player.core.ui.designsystem.components.rememberAppColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop

// 面板与控件浮层玻璃背景的快照状态: 播放器在面板或控件显示时捕获当前帧, 浮层材质据此采样;
// 预处理模式(实时采样关闭)同时生成已模糊的位图供背景源直接绘制(材质不再二次模糊), 无快照时回退半透色容器。
internal class PlayerPanelBackdropState {
    var snapshot by mutableStateOf<ImageBitmap?>(null)
    var blurredSnapshot by mutableStateOf<ImageBitmap?>(null)
    var realtimeSamplingEnabled by mutableStateOf(false)
    var miuixBackdrop: LayerBackdrop? = null
    var couiBackdrop: CouiBackdrop? = null
}

internal val LocalPlayerPanelBackdropState = compositionLocalOf<PlayerPanelBackdropState?> { null }

// 三套设计系统共用同一套控件颜色派发: 底色随浅暗, 无 dock 图标跟随浅暗的 onSurface,
// 有 dock 时图标与 dock 底色反转(亮底深图标、暗底白图标), 底衬与轨道同步按浅暗取色。
@Immutable
internal data class PlayerControlsColorScheme(
    val isDarkTheme: Boolean,
    val contentColor: Color,
    val chipContainerColor: Color,
    val seekbarTrackColor: Color,
    val dockFallbackColor: Color,
)

@Composable
internal fun rememberPlayerControlsColorScheme(applyDock: Boolean): PlayerControlsColorScheme {
    val designSystem = LocalDesignSystem.current
    val appColors = rememberAppColors()
    val isDarkTheme = appColors.background.luminance() < 0.5f
    return PlayerControlsColorScheme(
        isDarkTheme = isDarkTheme,
        contentColor = if (applyDock && isDarkTheme) Color.White else appColors.onSurface,
        chipContainerColor = when (designSystem) {
            DesignSystem.MATERIAL3 -> if (isDarkTheme) {
                Color.Black.copy(alpha = 0.38f)
            } else {
                Color.White.copy(alpha = 0.45f)
            }
            DesignSystem.MIUIX -> if (isDarkTheme) {
                Color.White.copy(alpha = 0.14f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }
            DesignSystem.COUI -> if (isDarkTheme) {
                Color.Black.copy(alpha = 0.45f)
            } else {
                Color.White.copy(alpha = 0.45f)
            }
        },
        seekbarTrackColor = if (isDarkTheme) {
            Color.White.copy(alpha = 0.3f)
        } else {
            Color.Black.copy(alpha = 0.18f)
        },
        dockFallbackColor = if (isDarkTheme) Color(0xCC1E1E22) else Color(0xCCF2F2F7),
    )
}

// 播放控件顶/底栏的玻璃 dock: 按设计系统以快照背景采样绘制容器面;
// 预处理模式背景源已是模糊位图, COUI 材质模糊半径归零避免二次计算, 无快照时回退半透色。
@Composable
internal fun Modifier.playerControlsDock(dark: Boolean, fallbackColor: Color): Modifier {
    val state = LocalPlayerPanelBackdropState.current
    val designSystem = LocalDesignSystem.current
    val snapshotAvailable = state?.snapshot != null
    val realtime = state?.realtimeSamplingEnabled == true
    val couiRenderer = remember(designSystem) {
        if (designSystem == DesignSystem.COUI &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        ) {
            runCatching { CouiFloatingRenderer.standalone() }.getOrNull()
        } else {
            null
        }
    }
    return when (designSystem) {
        DesignSystem.COUI -> {
            val backdrop = state?.couiBackdrop
            if (snapshotAvailable && backdrop != null && couiRenderer != null) {
                val material = if (!realtime) {
                    CouiGlassPanelDefaults.material(dark).copy(blurRadius = 0f)
                } else {
                    null
                }
                this.couiGlassPanel(
                    backdrop = backdrop,
                    renderer = couiRenderer,
                    dark = dark,
                    shape = CouiShape(24.dp),
                    material = material,
                )
            } else {
                this.background(fallbackColor, RoundedCornerShape(24.dp))
            }
        }
        // MIUIX 复刻上游原版控件, 不再接入玻璃底衬
        DesignSystem.MIUIX -> this
        DesignSystem.MATERIAL3 -> this.background(fallbackColor)
    }
}
