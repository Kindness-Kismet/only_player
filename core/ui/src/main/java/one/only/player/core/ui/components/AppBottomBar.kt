// 参考 Storage Redirect X 的 HyperOS 4 底栏适配（Kindness-Kismet，GPL-3.0-or-later）。
package one.only.player.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import one.only.player.core.model.AppEntry
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.ui.designsystem.icon
import one.only.player.core.ui.designsystem.labelRes
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

val StandardBottomBarContentHeight = 72.dp

private val navigationIconPlaceholder = ImageVector.Builder(
    name = "NavigationIconPlaceholder",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).build()

@Composable
fun AppBottomBar(
    currentEntry: AppEntry,
    entries: List<AppEntry>,
    navigationBarStyle: NavigationBarStyle,
    blurBackdrop: Backdrop?,
    modifier: Modifier = Modifier,
    applyWindowInsets: Boolean = true,
    barTagPrefix: String = "root",
    itemTestTag: (AppEntry) -> String = { "${barTagPrefix}_tab_${it.name.lowercase()}" },
    hyperOsBottomBarWidthPercent: Int = HyperOsBottomBarDefaults.DEFAULT_WIDTH_PERCENT,
    hyperOsMinimumHeight: Dp = HyperOsBottomBarDefaults.DEFAULT_HEIGHT_DP.dp,
    onHyperOsHeightChange: (Dp) -> Unit = {},
    contentFocusRequester: FocusRequester? = null,
    onEntrySelected: (AppEntry) -> Unit,
) {
    when (navigationBarStyle) {
        NavigationBarStyle.HYPER_OS_4 -> {
            val containerModifier = if (applyWindowInsets) {
                modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .union(WindowInsets.captionBar)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
            } else {
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            }
            Box(
                modifier = containerModifier,
                contentAlignment = Alignment.BottomCenter,
            ) {
                HyperOsBottomBar(
                    currentEntry = currentEntry,
                    entries = entries,
                    backdrop = blurBackdrop,
                    minimumHeight = hyperOsMinimumHeight,
                    onHeightChange = onHyperOsHeightChange,
                    onEntrySelected = onEntrySelected,
                    modifier = Modifier
                        .fillMaxWidth(
                            hyperOsBottomBarWidthPercent.coerceIn(HyperOsBottomBarDefaults.widthPercentRange) / 100f,
                        )
                        .testTag("${barTagPrefix}_navigation_bar_hyperos4"),
                )
            }
        }

        NavigationBarStyle.MIUIX -> {
            // 原生组件将 modifier 用于内部导航条，外层单独承接底部对齐。
            Box(modifier = modifier.testTag("${barTagPrefix}_navigation_bar_miuix")) {
                FloatingNavigationBar(
                    defaultWindowInsetsPadding = applyWindowInsets,
                ) {
                    entries.forEach { target ->
                        FloatingNavigationBarItem(
                            modifier = Modifier.testTag(itemTestTag(target)),
                            selected = currentEntry == target,
                            onClick = { onEntrySelected(target) },
                            icon = target.icon(isSelected = currentEntry == target),
                            label = stringResource(target.labelRes),
                        )
                    }
                }
            }
        }

        NavigationBarStyle.STANDARD -> {
            val isTv = isTvDevice() && contentFocusRequester != null
            val bottomBarFocusRequester = remember { FocusRequester() }
            if (isTv) {
                LaunchedEffect(Unit) { bottomBarFocusRequester.requestFocus() }
            }
            val barColor = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface
            val barModifier = modifier
                .fillMaxWidth()
                .surfaceBlur(blurBackdrop)
                .background(barColor)
                .then(if (applyWindowInsets) Modifier.windowInsetsPadding(standardBottomBarInsets()) else Modifier)
            val rowModifier = Modifier
                .fillMaxWidth()
                .then(
                    if (applyWindowInsets) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.displayCutout
                                .union(WindowInsets.navigationBars)
                                .only(WindowInsetsSides.Horizontal),
                        )
                    } else {
                        Modifier
                    },
                )
                .selectableGroup()
            Column(modifier = barModifier) {
                HorizontalDivider()
                Row(modifier = rowModifier) {
                    entries.forEach { target ->
                        StandardBottomBarItem(
                            entry = target,
                            isSelected = currentEntry == target,
                            testTag = itemTestTag(target),
                            focusRequester = bottomBarFocusRequester.takeIf { isTv && currentEntry == target },
                            upFocusRequester = contentFocusRequester,
                            onClick = { onEntrySelected(target) },
                        )
                    }
                }
            }
        }
    }
}

// 标准底栏只消费系统实际占用的空间，导航栏隐藏时最小间距为零。
@Composable
fun standardBottomBarInsets(): WindowInsets = WindowInsets.navigationBars
    .union(WindowInsets.displayCutout)
    .union(WindowInsets.captionBar)
    .only(WindowInsetsSides.Bottom)

@Composable
private fun HyperOsBottomBar(
    currentEntry: AppEntry,
    entries: List<AppEntry>,
    backdrop: Backdrop?,
    minimumHeight: Dp,
    onHeightChange: (Dp) -> Unit,
    onEntrySelected: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val unselectedColor = MiuixTheme.colorScheme.onBackground
    val selectedColor = if (MiuixTheme.isDynamicColor) MiuixTheme.colorScheme.primary else unselectedColor
    val labels = entries.map { stringResource(it.labelRes) }
    val items = remember(entries, currentEntry, labels, selectedColor, unselectedColor) {
        entries.mapIndexed { index, target ->
            val isSelected = currentEntry == target
            GlassNavigationItem(
                icon = navigationIconPlaceholder,
                label = labels[index],
                contentDescription = labels[index],
                badge = {
                    HyperOsNavigationIcon(
                        imageVector = target.icon(isSelected = isSelected),
                        tint = if (isSelected) selectedColor else unselectedColor,
                    )
                },
            )
        }
    }
    val colors = MiuixTheme.colorScheme
    // 模糊开启时由共享模糊绘制胶囊底色，原生底栏继续处理选中状态。
    val barColors = if (backdrop == null) colors else colors.copy(surfaceContainer = Color.Transparent)
    MiuixTheme(colors = barColors) {
        GlassNavigationBar(
            items = items,
            selectedIndex = entries.indexOf(currentEntry).coerceAtLeast(0),
            onSelect = { index -> onEntrySelected(entries[index]) },
            backdrop = null,
            modifier = modifier
                .surfaceBlur(backdrop, shape = CircleShape)
                .onSizeChanged { onHeightChange(with(density) { it.height.toDp() }) },
            defaultWindowInsetsPadding = false,
            height = minimumHeight,
        )
    }
}

// beta03 的 ColorProducer 缓存会漏画，使用普通 Icon 并抵消徽标槽位偏移。
@Composable
private fun HyperOsNavigationIcon(
    imageVector: ImageVector,
    tint: Color,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(GlassNavigationBarDefaults.IconSize)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(
                        x = 12.dp.roundToPx() - placeable.width,
                        y = placeable.height - 14.dp.roundToPx(),
                    )
                }
            },
    )
}

@Composable
private fun RowScope.StandardBottomBarItem(
    entry: AppEntry,
    isSelected: Boolean,
    testTag: String,
    itemHeight: Dp = StandardBottomBarContentHeight,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val tint = if (isSelected) {
        MiuixTheme.colorScheme.onSurfaceContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.45f)
    }
    val label = stringResource(entry.labelRes)
    val tvFocusModifier = if (isTvDevice() && upFocusRequester != null) {
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { up = upFocusRequester }
            .tvFocusRing(shape = RoundedCornerShape(12.dp))
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .height(itemHeight)
            .weight(1f)
            .testTag(testTag)
            .then(tvFocusModifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = entry.icon(isSelected = isSelected),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
