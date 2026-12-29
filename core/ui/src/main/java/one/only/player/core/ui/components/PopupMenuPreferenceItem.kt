package one.only.player.core.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import one.only.player.core.model.PopupMenuStyle
import one.only.player.core.ui.designsystem.BarStyleIcons
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils

private val TrailingValueBlurRadius = 4.dp
private val TrailingValueLayerOutsets = LayerOutsets(left = 12.dp, top = 16.dp, right = 12.dp, bottom = 16.dp)

// 静态且不超过 7 项的单值设置行：默认走原生 OverlayListPopup、HyperOS 4 走 GlassDropdownPopup；
// 两种样式均覆盖右侧值区域并在开合期间柔焦淡出/淡入文字与上下箭头。
@Composable
fun PopupMenuPreferenceItem(
    title: String,
    value: String,
    menuItems: List<AppPopupMenuItem>,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    isEnabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val isHyperOs = LocalPopupMenuStyle.current == PopupMenuStyle.HYPER_OS_4
    val valueColor = MiuixTheme.colorScheme.onSurfaceVariantActions.applyAlpha(isEnabled)
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val popupVisibleState = remember { mutableStateOf(false) }
    val backdrop = if (isHyperOs) LocalPopupBackdrop.current else null

    LaunchedEffect(expanded, isHyperOs) {
        if (expanded) {
            popupVisibleState.value = true
        } else if (isHyperOs && popupVisibleState.value) {
            // 等待 GlassDropdownPopup 播完弹性收起动画后再卸载宿主。
            delay(GlassPopupExitDelayMillis)
            popupVisibleState.value = false
        }
    }

    LaunchedEffect(isEnabled) {
        if (!isEnabled) expanded = false
    }

    val isTrailingHidden = expanded || popupVisibleState.value
    // 复用 c001apk（Miuix GlassPopupAnchorValueNode）的淡入淡出与柔焦过渡，宿主卸载后仍可播完。
    val trailingAlpha by animateFloatAsState(
        targetValue = if (isTrailingHidden) 0f else 1f,
        animationSpec = GlassMotion.default(),
        label = "popupTrailingValueAlpha",
    )
    PreferenceContainer(modifier = modifier) {
        BasicComponent(
            title = title,
            summary = description,
            startAction = icon?.let { { PreferenceIcon(it, isEnabled) } },
            endActions = {
                Box(
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        if (coordinates.isAttached) {
                            anchorBounds = coordinates.boundsInWindow()
                        }
                    },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(
                        modifier = Modifier.graphicsLayer {
                            val currentAlpha = trailingAlpha.coerceIn(0f, 1f)
                            alpha = currentAlpha
                            val blurPx = TrailingValueBlurRadius.toPx() * (1f - currentAlpha)
                            renderEffect = if (blurPx > 0.1f) BlurEffect(blurPx, blurPx, TileMode.Decal) else null
                            outsets = if (currentAlpha < 1f) TrailingValueLayerOutsets else LayerOutsets.Zero
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.widthIn(max = PreferenceTrailingValueMaxWidth)) {
                            Text(
                                text = value,
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = valueColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val arrowColorFilter = remember(valueColor) { ColorFilter.tint(valueColor) }
                        Image(
                            modifier = Modifier.size(width = 10.dp, height = 16.dp),
                            imageVector = BarStyleIcons.ArrowUpDown,
                            colorFilter = arrowColorFilter,
                            contentDescription = null,
                        )
                    }
                    if (!isHyperOs) {
                        OverlayListPopup(
                            show = expanded,
                            popupPositionProvider = OverlapValuePositionProvider,
                            alignment = PopupPositionProvider.Align.End,
                            popupModifier = Modifier.semantics { testTagsAsResourceId = true },
                            onDismissRequest = { expanded = false },
                            onDismissFinished = { popupVisibleState.value = false },
                        ) {
                            StandardPopupItems(
                                groups = listOf(menuItems),
                                itemCount = menuItems.size,
                                onDismissRequest = { expanded = false },
                            )
                        }
                    }
                }
            },
            holdDownState = isTrailingHidden,
            onClick = if (isEnabled) ({ expanded = true }) else null,
            enabled = isEnabled,
        )
    }

    if (!isHyperOs || !popupVisibleState.value) return

    MiuixPopupUtils.PopupLayout(
        visible = popupVisibleState,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        enableWindowDim = false,
        enableBackHandler = false,
        renderInRootScaffold = true,
    ) {
        var animatedShow by remember { mutableStateOf(false) }
        LaunchedEffect(expanded) {
            if (expanded) {
                if (!animatedShow) withFrameNanos { }
                animatedShow = true
            } else {
                animatedShow = false
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true },
        ) {
            GlassDropdownPopup(
                show = animatedShow,
                onDismissRequest = { expanded = false },
                anchorBounds = anchorBounds,
                backdrop = backdrop,
            ) {
                HyperOsPopupItems(
                    groups = listOf(menuItems),
                    onDismissRequest = { expanded = false },
                )
            }
        }
    }
}
