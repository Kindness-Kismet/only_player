package one.only.player.settings.screens.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.model.AppEntry
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.BottomNavigation
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppBottomBar
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppPopupMenu
import one.only.player.core.ui.components.AppPopupMenuItem
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PopupMenuPreferenceItem
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.icon
import one.only.player.core.ui.designsystem.labelRes
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.settings.composables.SettingsResetButton
import one.only.player.settings.composables.SettingsSectionTitle
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CustomizeNavigationScreen(
    onNavigateUp: () -> Unit,
    viewModel: AppearancePreferencesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NavigationEditor(state.preferences, onNavigateUp) {
        viewModel.onEvent(AppearancePreferencesEvent.UpdateNavigation(it))
    }
}

@Composable
private fun NavigationEditor(
    preferences: ApplicationPreferences,
    onNavigateUp: () -> Unit,
    onChange: (BottomNavigation) -> Unit,
) {
    val navigation = preferences.bottomNavigation
    val scrollBehavior = MiuixScrollBehavior()
    val tabs = navigation.tabs
    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(R.string.customize_navigation),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    AppIconButton(onClick = onNavigateUp, modifier = Modifier.padding(start = 12.dp).testTag("button_navigation_back")) {
                        Icon(AppIcons.ArrowBack, stringResource(R.string.navigate_up), tint = MiuixTheme.colorScheme.onBackground)
                    }
                },
                actions = {
                    SettingsResetButton(stringResource(R.string.reset), "btn_navigation_reset") { onChange(BottomNavigation()) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection).verticalScroll(rememberScrollState())
                .padding(padding.withBottomFallback()).padding(top = PageContentTopPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
        ) {
            SettingsSectionTitle(stringResource(R.string.navigation_preview))
            NavigationBarPreview(
                navigation = navigation,
                navigationBarStyle = preferences.navigationBarStyle,
                hyperOsBottomBarWidthPercent = preferences.hyperOsBottomBarWidthPercent,
                hyperOsBottomBarHeightDp = preferences.hyperOsBottomBarHeightDp,
            )
            PreferenceGroup {
                PopupMenuPreferenceItem(
                    modifier = Modifier.testTag("item_navigation_startup"),
                    title = stringResource(R.string.navigation_start_page),
                    description = stringResource(navigation.startTab.labelRes),
                    menuItems = tabs.map { entry ->
                        AppPopupMenuItem(
                            text = stringResource(entry.labelRes),
                            testTag = "option_start_${entry.name.lowercase()}",
                            isSelected = navigation.startTab == entry,
                            onClick = { onChange(navigation.startOn(entry)) },
                        )
                    },
                )
            }
            SettingsSectionTitle(stringResource(R.string.navigation_visible))
            Card(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, entry ->
                    NavigationRow(entry, index, tabs.size, onMove = { offset ->
                        val order = tabs.toMutableList()
                        order.add(index + offset, order.removeAt(index))
                        onChange(navigation.arrange(order))
                    }) { onChange(navigation.arrange(tabs - entry)) }
                }
            }
            SettingsSectionTitle(stringResource(R.string.navigation_hidden))
            Card(Modifier.fillMaxWidth()) {
                val replaceableTabs = tabs.filter { it != BottomNavigation.FIXED_TAB }
                (BottomNavigation.optional - tabs.toSet()).forEach { entry ->
                    var isReplaceMenuExpanded by remember(entry) { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        NavigationRow(entry, -1, tabs.size) {
                            if (tabs.size == BottomNavigation.MAX_TABS) {
                                isReplaceMenuExpanded = true
                            } else {
                                onChange(navigation.arrange(tabs + entry))
                            }
                        }
                        AppPopupMenu(
                            expanded = isReplaceMenuExpanded && tabs.size == BottomNavigation.MAX_TABS,
                            onDismissRequest = { isReplaceMenuExpanded = false },
                            groups = listOf(
                                replaceableTabs.map { target ->
                                    AppPopupMenuItem(
                                        text = stringResource(target.labelRes),
                                        icon = target.icon(),
                                        testTag = "replace_tab_${target.name.lowercase()}",
                                        onClick = {
                                            onChange(navigation.arrange(tabs.map { if (it == target) entry else it }))
                                        },
                                    )
                                },
                            ),
                        )
                    }
                }
            }
            Text(stringResource(R.string.navigation_hint), modifier = Modifier.padding(horizontal = 12.dp), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
    }
}

@Composable
private fun NavigationRow(entry: AppEntry, index: Int, count: Int, onMove: (Int) -> Unit = {}, onToggle: () -> Unit) {
    val name = entry.name.lowercase()
    val isFixed = entry == BottomNavigation.FIXED_TAB
    val canToggle = !isFixed && (index < 0 || count > BottomNavigation.MIN_TABS)
    val colors = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().testTag("navigation_$name").clickable(enabled = canToggle, onClick = onToggle)
            .heightIn(min = 58.dp).padding(start = 18.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(entry.icon(), null, Modifier.size(23.dp), tint = colors.onSurface)
        Text(stringResource(entry.labelRes), Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 16.sp)
        if (index > 0) {
            AppIconButton(onClick = { onMove(-1) }, modifier = Modifier.testTag("move_up_$name")) {
                Icon(AppIcons.ArrowUpward, stringResource(R.string.home_move_earlier), tint = colors.onSurface)
            }
        }
        if (index in 0 until count - 1) {
            AppIconButton(onClick = { onMove(1) }, modifier = Modifier.testTag("move_down_$name")) {
                Icon(AppIcons.ArrowDownward, stringResource(R.string.home_move_later), tint = colors.onSurface)
            }
        }
        if (isFixed) {
            Text(stringResource(R.string.navigation_fixed), Modifier.padding(horizontal = 8.dp), fontSize = 14.sp, color = colors.onSurfaceVariantSummary)
            return@Row
        }
        if (canToggle) {
            AppIconButton(onClick = onToggle, modifier = Modifier.testTag("toggle_tab_$name")) {
                if (index < 0) {
                    Icon(AppIcons.AddPlain, stringResource(R.string.add), tint = colors.primary)
                } else {
                    Icon(AppIcons.Remove, stringResource(R.string.remove), tint = colors.onSurfaceVariantSummary)
                }
            }
        }
    }
}

@Composable
private fun NavigationBarPreview(
    navigation: BottomNavigation,
    navigationBarStyle: NavigationBarStyle,
    hyperOsBottomBarWidthPercent: Int,
    hyperOsBottomBarHeightDp: Int,
) {
    var previewSelected by rememberSaveable { mutableStateOf(navigation.startTab) }
    LaunchedEffect(navigation.tabs, navigation.startTab) {
        if (previewSelected !in navigation.tabs) {
            previewSelected = navigation.startTab
        }
    }
    val colors = MiuixTheme.colorScheme
    val isStandard = navigationBarStyle == NavigationBarStyle.STANDARD
    val frameShape = RoundedCornerShape(bottomStart = PREVIEW_FRAME_RADIUS, bottomEnd = PREVIEW_FRAME_RADIUS)
    val frameStrokeColor = colors.onSurface.copy(alpha = 0.16f)
    val surfaceColor = colors.surface
    val canvasColor = colors.onSurface.copy(alpha = 0.04f)
    val bottomAreaModifier = if (isStandard) {
        Modifier.fillMaxWidth().background(surfaceColor)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(top = if (navigationBarStyle == NavigationBarStyle.MIUIX) 6.dp else 0.dp)
    }

    // 模拟手机底部取景窗并复用实际底栏，使标准贴底与悬浮留白都符合真实观感。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(frameShape)
            .background(canvasColor)
            .drawWithContent {
                drawContent()
                val strokePx = PREVIEW_FRAME_STROKE.toPx()
                val halfStroke = strokePx / 2f
                val cornerPx = PREVIEW_FRAME_RADIUS.toPx() - halfStroke
                val path = Path().apply {
                    moveTo(halfStroke, 0f)
                    lineTo(halfStroke, size.height - cornerPx)
                    quadraticTo(halfStroke, size.height - halfStroke, cornerPx, size.height - halfStroke)
                    lineTo(size.width - cornerPx, size.height - halfStroke)
                    quadraticTo(size.width - halfStroke, size.height - halfStroke, size.width - halfStroke, size.height - cornerPx)
                    lineTo(size.width - halfStroke, 0f)
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.32f to frameStrokeColor,
                        1f to frameStrokeColor,
                    ),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
            .testTag("preview_navigation_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PreviewSkeletonList(
                surfaceColor = surfaceColor,
                barColor = colors.onSurface.copy(alpha = 0.09f),
                subBarColor = colors.onSurface.copy(alpha = 0.055f),
            )
            Column(modifier = bottomAreaModifier) {
                AppBottomBar(
                    currentEntry = previewSelected,
                    entries = navigation.tabs,
                    navigationBarStyle = navigationBarStyle,
                    blurBackdrop = null,
                    applyWindowInsets = false,
                    barTagPrefix = "preview",
                    itemTestTag = { "preview_navigation_tab_${it.name.lowercase()}" },
                    hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
                    hyperOsMinimumHeight = hyperOsBottomBarHeightDp.coerceIn(HyperOsBottomBarDefaults.heightDpRange).dp,
                    onEntrySelected = { previewSelected = it },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 4.dp)
                            .background(colors.onSurface.copy(alpha = 0.28f), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewSkeletonList(
    surfaceColor: Color,
    barColor: Color,
    subBarColor: Color,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(2) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 28.dp)
                            .background(barColor, RoundedCornerShape(8.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.54f)
                                .height(8.dp)
                                .background(barColor, CircleShape),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.36f)
                                .height(6.dp)
                                .background(subBarColor, CircleShape),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(Brush.verticalGradient(listOf(surfaceColor, Color.Transparent))),
        )
    }
}

private val PREVIEW_FRAME_RADIUS = 28.dp
private val PREVIEW_FRAME_STROKE = 1.25.dp
