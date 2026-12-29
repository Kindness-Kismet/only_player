package one.only.player.core.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.ui.graphics.ColorFilter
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils

// 静态且不超过 7 项的单值设置行：当前值右置，弹出菜单紧贴右侧触发区域展开。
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
        if (!isHyperOs) {
            popupVisibleState.value = false
            return@LaunchedEffect
        }
        if (expanded) {
            popupVisibleState.value = true
        } else if (popupVisibleState.value) {
            delay(GlassPopupExitDelayMillis)
            popupVisibleState.value = false
        }
    }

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
                        AppPopupMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            groups = listOf(menuItems),
                        )
                    }
                }
            },
            holdDownState = expanded,
            onClick = if (isEnabled) ({ expanded = true }) else null,
            enabled = isEnabled,
        )
    }

    if (isHyperOs) {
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
                // 使用 GlassPopup 而非 GlassTransformPopup，规避 miuix 0.9.5-rc06 关闭回弹负圆角崩溃。
                GlassPopup(
                    show = animatedShow,
                    onDismissRequest = { expanded = false },
                    anchorBounds = anchorBounds,
                    backdrop = backdrop,
                    horizontalAlignment = Alignment.End,
                ) {
                    HyperOsPopupItems(
                        groups = listOf(menuItems),
                        onDismissRequest = { expanded = false },
                    )
                }
            }
        }
    }
}
