package one.only.player.settings.screens.appearance

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import kotlin.math.roundToInt
import one.only.player.core.common.PredictiveBackSupport
import one.only.player.core.model.AppPaletteStyle
import one.only.player.core.model.ColorSource
import one.only.player.core.model.CouiColorMode
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.HyperOsBottomBarDefaults
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.model.Material3TopBarStyle
import one.only.player.core.model.MiuixColorMode
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.model.ThemeConfig
import one.only.player.core.model.TopBarStyle
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton as IconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppScalePreference
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.DoneCancelDialog
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.RadioTextButton
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppColorPicker
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppPreferenceCard
import one.only.player.core.ui.designsystem.components.AppPreferenceRow
import one.only.player.core.ui.designsystem.components.AppSliderRow
import one.only.player.core.ui.designsystem.components.AppSwitchRow
import one.only.player.core.ui.designsystem.components.appListSpacing
import one.only.player.core.ui.designsystem.components.appPageHorizontalPadding
import one.only.player.core.ui.designsystem.components.appPageTopPadding
import one.only.player.core.ui.designsystem.components.rememberAppScrollBehavior
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.settings.composables.OptionsDialog
import one.only.player.settings.extensions.name
import one.only.player.settings.utils.LocalesHelper

@Composable
fun AppearancePreferencesScreen(
    onNavigateUp: () -> Unit,
    viewModel: AppearancePreferencesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val onPredictiveBackToggle: (Boolean) -> Unit = onPredictiveBackToggle@{ isEnabled ->
        if (!PredictiveBackSupport.setEnabled(context.applicationInfo, isEnabled)) {
            return@onPredictiveBackToggle
        }
        viewModel.onEvent(
            AppearancePreferencesEvent.ToggleEnablePredictiveBack(
                isEnabled = isEnabled,
                onApplied = {
                    activity?.recreate()
                },
            ),
        )
    }

    AppearancePreferencesContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onPredictiveBackToggle = onPredictiveBackToggle,
        onNavigateUp = onNavigateUp,
    )
}

@Composable
private fun AppearancePreferencesContent(
    uiState: AppearancePreferencesUiState,
    onEvent: (AppearancePreferencesEvent) -> Unit,
    onPredictiveBackToggle: (Boolean) -> Unit = {},
    onNavigateUp: () -> Unit = {},
) {
    val scrollBehavior = rememberAppScrollBehavior()
    val preferences = uiState.preferences
    // COUI 模式下短选项走锚定下拉，其余模式沿用对话框
    var expandedSelection by remember { mutableStateOf<AppearancePreferenceDialog?>(null) }
    val showSelection: (AppearancePreferenceDialog) -> Unit = { dialog ->
        if (preferences.designSystem == DesignSystem.COUI) {
            expandedSelection = dialog
        } else {
            onEvent(AppearancePreferencesEvent.ShowDialog(dialog))
        }
    }
    val appLanguages = remember { LocalesHelper.appSupportedLocales }
    val shouldShowPredictiveBack = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    val shouldShowNavigationBarBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        preferences.navigationBarStyle.canBlurBackground
    val shouldShowTopBarBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // 语言下拉：首项为系统默认，其后为受支持语言
    val languageTags = remember(appLanguages) { listOf("") + appLanguages.map { it.second } }
    val languageLabelSystem = stringResource(id = R.string.system_default)
    val languageLabels = remember(appLanguages, languageLabelSystem) {
        listOf(languageLabelSystem) + appLanguages.map { it.first }
    }
    val languageIndex = languageTags.indexOf(preferences.appLanguage).coerceAtLeast(0)

    val themeConfigs = remember { ThemeConfig.entries }

    val horizontalPadding = appPageHorizontalPadding()

    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = stringResource(id = R.string.appearance_name),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("button_appearance_back"),
                    ) {
                        AppIcon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(state = rememberScrollState())
                .padding(innerPadding.withBottomFallback())
                .padding(top = appPageTopPadding(PageContentTopPadding))
                .padding(horizontal = horizontalPadding),
            verticalArrangement = Arrangement.spacedBy(appListSpacing(SettingsGroupGap)),
        ) {
            AppPreferenceCard(modifier = Modifier.fillMaxWidth()) {
                AppPreferenceRow(
                    modifier = Modifier.testTag("item_settings_appearance_language"),
                    title = stringResource(id = R.string.app_language),
                    summary = languageLabels[languageIndex],
                    icon = AppIcons.Language,
                    onClick = {
                        onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.AppLanguage))
                    },
                )
                Box {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_theme"),
                        title = stringResource(id = R.string.theme_mode),
                        summary = preferences.themeConfig.name(),
                        icon = AppIcons.DarkMode,
                        onClick = { showSelection(AppearancePreferenceDialog.Theme) },
                    )
                    AppearanceCouiMenu(
                        expanded = expandedSelection == AppearancePreferenceDialog.Theme,
                        onDismissRequest = { expandedSelection = null },
                        options = ThemeConfig.entries.map { config ->
                            config.name() to { onEvent(AppearancePreferencesEvent.UpdateThemeConfig(config)) }
                        },
                        selectedIndex = ThemeConfig.entries.indexOf(preferences.themeConfig),
                    )
                }
                Box {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_color_source"),
                        title = stringResource(id = R.string.color_source),
                        summary = preferences.colorSource.name(),
                        icon = AppIcons.Appearance,
                        onClick = { showSelection(AppearancePreferenceDialog.ColorSource) },
                    )
                    AppearanceCouiMenu(
                        expanded = expandedSelection == AppearancePreferenceDialog.ColorSource,
                        onDismissRequest = { expandedSelection = null },
                        options = ColorSource.entries.map { source ->
                            source.name() to { onEvent(AppearancePreferencesEvent.UpdateColorSource(source)) }
                        },
                        selectedIndex = ColorSource.entries.indexOf(preferences.colorSource),
                    )
                }
                if (preferences.colorSource == ColorSource.CUSTOM) {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_seed_color"),
                        title = stringResource(id = R.string.seed_color),
                        summary = "#%06X".format(preferences.seedColor and 0xFFFFFF),
                        icon = AppIcons.ColorFilter,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.SeedColor))
                        },
                    )
                }
                AppPreferenceRow(
                    modifier = Modifier.testTag("item_settings_appearance_palette_style"),
                    title = stringResource(id = R.string.palette_style),
                    summary = preferences.paletteStyle.name(),
                    icon = AppIcons.Brush,
                    onClick = {
                        onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.PaletteStyle))
                    },
                )
                Box {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_design_system"),
                        title = stringResource(id = R.string.design_system),
                        summary = preferences.designSystem.name(),
                        icon = AppIcons.Style,
                        onClick = { showSelection(AppearancePreferenceDialog.DesignSystem) },
                    )
                    AppearanceCouiMenu(
                        expanded = expandedSelection == AppearancePreferenceDialog.DesignSystem,
                        onDismissRequest = { expandedSelection = null },
                        options = DesignSystem.entries.map { system ->
                            system.name() to { onEvent(AppearancePreferencesEvent.UpdateDesignSystem(system)) }
                        },
                        selectedIndex = DesignSystem.entries.indexOf(preferences.designSystem),
                    )
                }
                if (preferences.designSystem == DesignSystem.COUI) {
                    Box {
                        AppPreferenceRow(
                            modifier = Modifier.testTag("item_settings_appearance_coui_color_mode"),
                            title = stringResource(id = R.string.coui_color_mode),
                            summary = preferences.couiColorMode.name(),
                            icon = AppIcons.TextColor,
                            onClick = { showSelection(AppearancePreferenceDialog.CouiColorMode) },
                        )
                        AppearanceCouiMenu(
                            expanded = expandedSelection == AppearancePreferenceDialog.CouiColorMode,
                            onDismissRequest = { expandedSelection = null },
                            options = CouiColorMode.entries.map { mode ->
                                mode.name() to { onEvent(AppearancePreferencesEvent.UpdateCouiColorMode(mode)) }
                            },
                            selectedIndex = CouiColorMode.entries.indexOf(preferences.couiColorMode),
                        )
                    }
                    Box {
                        AppPreferenceRow(
                            modifier = Modifier.testTag("item_settings_appearance_coui_material_style"),
                            title = stringResource(id = R.string.coui_material_style),
                            summary = preferences.couiMaterialStyle.name(),
                            icon = AppIcons.Background,
                            onClick = { showSelection(AppearancePreferenceDialog.CouiMaterialStyle) },
                        )
                        AppearanceCouiMenu(
                            expanded = expandedSelection == AppearancePreferenceDialog.CouiMaterialStyle,
                            onDismissRequest = { expandedSelection = null },
                            options = CouiMaterialStyle.entries.map { style ->
                                style.name() to { onEvent(AppearancePreferencesEvent.UpdateCouiMaterialStyle(style)) }
                            },
                            selectedIndex = CouiMaterialStyle.entries.indexOf(preferences.couiMaterialStyle),
                        )
                    }
                }
                // 各设计系统专属的顶栏与底栏设置，互不共用
                if (preferences.designSystem == DesignSystem.MATERIAL3) {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_material3_top_bar_style"),
                        title = stringResource(R.string.top_bar_style),
                        summary = preferences.material3TopBarStyle.name(),
                        icon = AppIcons.Title,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.Material3TopBarStyle))
                        },
                    )
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_material3_navigation_bar_style"),
                        title = stringResource(R.string.navigation_bar_style),
                        summary = preferences.material3NavigationBarStyle.name(),
                        icon = AppIcons.SmartButton,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.Material3NavigationBarStyle))
                        },
                    )
                }
                // MIUIX 专属调谐
                if (preferences.designSystem == DesignSystem.MIUIX) {
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_miuix_color_mode"),
                        title = stringResource(id = R.string.miuix_color_mode),
                        summary = preferences.miuixColorMode.name(),
                        icon = AppIcons.TextColor,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.MiuixColorMode))
                        },
                    )
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_top_bar_style"),
                        title = stringResource(R.string.top_bar_style),
                        summary = preferences.topBarStyle.name(),
                        icon = AppIcons.Title,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.TopBarStyle))
                        },
                    )
                    AppPreferenceRow(
                        modifier = Modifier.testTag("item_settings_appearance_navigation_bar_style"),
                        title = stringResource(id = R.string.navigation_bar_style),
                        summary = preferences.navigationBarStyle.name(),
                        icon = AppIcons.SmartButton,
                        onClick = {
                            onEvent(AppearancePreferencesEvent.ShowDialog(AppearancePreferenceDialog.NavigationBarStyle))
                        },
                    )
                    if (preferences.navigationBarStyle == NavigationBarStyle.HYPER_OS_4) {
                        val widthRange = HyperOsBottomBarDefaults.widthPercentRange
                        val heightRange = HyperOsBottomBarDefaults.heightDpRange
                        AppSliderRow(
                            modifier = Modifier.testTag("slider_settings_hyperos_bottom_bar_width"),
                            title = stringResource(R.string.hyperos_bottom_bar_width),
                            value = preferences.hyperOsBottomBarWidthPercent.coerceIn(widthRange).toFloat(),
                            valueText = stringResource(R.string.bottom_bar_width_value, preferences.hyperOsBottomBarWidthPercent),
                            valueRange = widthRange.first.toFloat()..widthRange.last.toFloat(),
                            steps = widthRange.last - widthRange.first - 1,
                            onValueChange = { onEvent(AppearancePreferencesEvent.UpdateHyperOsBottomBarWidth(it.roundToInt())) },
                        )
                        AppSliderRow(
                            modifier = Modifier.testTag("slider_settings_hyperos_bottom_bar_height"),
                            title = stringResource(R.string.hyperos_bottom_bar_height),
                            value = preferences.hyperOsBottomBarHeightDp.coerceIn(heightRange).toFloat(),
                            valueText = stringResource(R.string.bottom_bar_height_value, preferences.hyperOsBottomBarHeightDp),
                            valueRange = heightRange.first.toFloat()..heightRange.last.toFloat(),
                            steps = heightRange.last - heightRange.first - 1,
                            onValueChange = { onEvent(AppearancePreferencesEvent.UpdateHyperOsBottomBarHeight(it.roundToInt())) },
                        )
                    }
                    if (shouldShowTopBarBlur) {
                        AppSwitchRow(
                            modifier = Modifier.testTag("switch_settings_appearance_top_bar_blur"),
                            title = stringResource(id = R.string.top_bar_blur),
                            summary = stringResource(id = R.string.top_bar_blur_description),
                            icon = AppIcons.BlurOn,
                            checked = preferences.shouldBlurTopBar,
                            onCheckedChange = {
                                onEvent(AppearancePreferencesEvent.ToggleBlurTopBar)
                            },
                        )
                    }
                    if (shouldShowNavigationBarBlur) {
                        AppSwitchRow(
                            modifier = Modifier.testTag("switch_settings_appearance_navigation_bar_blur"),
                            title = stringResource(id = R.string.floating_navigation_bar_blur),
                            summary = stringResource(id = R.string.floating_navigation_bar_blur_description),
                            icon = AppIcons.BlurOn,
                            checked = preferences.shouldBlurNavigationBar,
                            onCheckedChange = {
                                onEvent(AppearancePreferencesEvent.ToggleBlurNavigationBar)
                            },
                        )
                    }
                }
            }

            AppPreferenceCard(modifier = Modifier.fillMaxWidth()) {
                AppSwitchRow(
                    modifier = Modifier.testTag("switch_settings_appearance_show_cloud_tab"),
                    title = stringResource(id = R.string.show_cloud_tab),
                    summary = stringResource(id = R.string.show_cloud_tab_description),
                    icon = AppIcons.Cloud,
                    checked = preferences.shouldShowCloudTab,
                    onCheckedChange = { onEvent(AppearancePreferencesEvent.ToggleShowCloudTab) },
                )
                AppSwitchRow(
                    modifier = Modifier.testTag("switch_settings_appearance_title_long_press_home"),
                    title = stringResource(id = R.string.home_title_long_press_to_root),
                    summary = stringResource(id = R.string.home_title_long_press_to_root_description),
                    icon = AppIcons.Title,
                    checked = preferences.shouldNavigateHomeOnTitleLongPress,
                    onCheckedChange = {
                        onEvent(AppearancePreferencesEvent.ToggleNavigateHomeOnTitleLongPress)
                    },
                )
                if (shouldShowPredictiveBack) {
                    AppSwitchRow(
                        modifier = Modifier.testTag("switch_settings_appearance_predictive_back"),
                        title = stringResource(id = R.string.predictive_back_gesture),
                        summary = stringResource(id = R.string.predictive_back_gesture_description),
                        icon = AppIcons.SwipeHorizontal,
                        checked = preferences.shouldEnablePredictiveBack,
                        onCheckedChange = onPredictiveBackToggle,
                    )
                }
            }
            AppPreferenceCard(modifier = Modifier.fillMaxWidth()) {
                AppScalePreference(
                    scale = preferences.appScale,
                    onScaleChange = { onEvent(AppearancePreferencesEvent.UpdateAppScale(it)) },
                )
            }
        }

        AppDialogHost(dialog = uiState.showDialog) { showDialog ->
            when (showDialog) {
                AppearancePreferenceDialog.Material3TopBarStyle -> {
                    OptionsDialog(
                        text = stringResource(R.string.top_bar_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(Material3TopBarStyle.entries) { style ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_material3_top_bar_style_${style.name.lowercase()}",
                                ),
                                text = style.name(),
                                isSelected = style == preferences.material3TopBarStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateMaterial3TopBarStyle(style))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.Material3NavigationBarStyle -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.navigation_bar_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(Material3NavigationBarStyle.entries) { style ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_material3_navigation_bar_style_${style.name.lowercase()}",
                                ),
                                text = style.name(),
                                isSelected = style == preferences.material3NavigationBarStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateMaterial3NavigationBarStyle(style))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.MiuixColorMode -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.miuix_color_mode),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(MiuixColorMode.entries) { miuixColorMode ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_miuix_color_mode_${miuixColorMode.name.lowercase()}",
                                ),
                                text = miuixColorMode.name(),
                                isSelected = miuixColorMode == preferences.miuixColorMode,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateMiuixColorMode(miuixColorMode))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.TopBarStyle -> {
                    OptionsDialog(
                        text = stringResource(R.string.top_bar_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(TopBarStyle.entries) { style ->
                            RadioTextButton(
                                modifier = Modifier.testTag("option_settings_top_bar_style_${style.name.lowercase()}"),
                                text = style.name(),
                                isSelected = style == preferences.topBarStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateTopBarStyle(style))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.NavigationBarStyle -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.navigation_bar_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(NavigationBarStyle.entries) { style ->
                            RadioTextButton(
                                modifier = Modifier.testTag("option_settings_navigation_bar_style_${style.name.lowercase()}"),
                                text = style.name(),
                                isSelected = style == preferences.navigationBarStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateNavigationBarStyle(style))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.AppLanguage -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.app_language),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        itemsIndexed(languageLabels) { index, label ->
                            RadioTextButton(
                                modifier = Modifier.testTag("option_settings_appearance_language_$index"),
                                text = label,
                                isSelected = index == languageIndex,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateAppLanguage(languageTags[index]))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.Theme -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.theme_mode),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(themeConfigs) { themeConfig ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_theme_${themeConfig.name.lowercase()}",
                                ),
                                text = themeConfig.name(),
                                isSelected = themeConfig == preferences.themeConfig,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateThemeConfig(themeConfig))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.DesignSystem -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.design_system),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(DesignSystem.entries) { designSystem ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_design_system_${designSystem.name.lowercase()}",
                                ),
                                text = designSystem.name(),
                                isSelected = designSystem == preferences.designSystem,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateDesignSystem(designSystem))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.CouiColorMode -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.coui_color_mode),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(CouiColorMode.entries) { couiColorMode ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_coui_color_mode_${couiColorMode.name.lowercase()}",
                                ),
                                text = couiColorMode.name(),
                                isSelected = couiColorMode == preferences.couiColorMode,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateCouiColorMode(couiColorMode))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.ColorSource -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.color_source),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(ColorSource.entries) { colorSource ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_color_source_${colorSource.name.lowercase()}",
                                ),
                                text = colorSource.name(),
                                isSelected = colorSource == preferences.colorSource,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateColorSource(colorSource))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.PaletteStyle -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.palette_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(AppPaletteStyle.entries) { paletteStyle ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_palette_style_${paletteStyle.name.lowercase()}",
                                ),
                                text = paletteStyle.name(),
                                isSelected = paletteStyle == preferences.paletteStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdatePaletteStyle(paletteStyle))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }

                AppearancePreferenceDialog.SeedColor -> {
                    var pickedColor by remember(preferences.seedColor) { mutableStateOf(Color(preferences.seedColor)) }
                    DoneCancelDialog(
                        title = stringResource(id = R.string.seed_color),
                        onDoneClick = {
                            onEvent(
                                AppearancePreferencesEvent.UpdateSeedColor(
                                    pickedColor.toArgb().toLong() and 0xFFFFFFFFL,
                                ),
                            )
                            onEvent(AppearancePreferencesEvent.ShowDialog(null))
                        },
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        AppColorPicker(
                            color = pickedColor,
                            onColorChange = { pickedColor = it },
                        )
                    }
                }

                AppearancePreferenceDialog.CouiMaterialStyle -> {
                    OptionsDialog(
                        text = stringResource(id = R.string.coui_material_style),
                        onDismissClick = { onEvent(AppearancePreferencesEvent.ShowDialog(null)) },
                    ) {
                        items(CouiMaterialStyle.entries) { couiMaterialStyle ->
                            RadioTextButton(
                                modifier = Modifier.testTag(
                                    "option_settings_appearance_coui_material_style_${couiMaterialStyle.name.lowercase()}",
                                ),
                                text = couiMaterialStyle.name(),
                                isSelected = couiMaterialStyle == preferences.couiMaterialStyle,
                                onClick = {
                                    onEvent(AppearancePreferencesEvent.UpdateCouiMaterialStyle(couiMaterialStyle))
                                    onEvent(AppearancePreferencesEvent.ShowDialog(null))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

// COUI 短选项下拉锚定菜单，其余模式由调用方走对话框
@Composable
private fun AppearanceCouiMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<Pair<String, () -> Unit>>,
    selectedIndex: Int = -1,
) {
    if (!expanded) return
    CouiMenu(
        expanded = true,
        onDismissRequest = onDismissRequest,
        items = options.mapIndexed { index, option ->
            CouiMenuItem(value = index, text = option.first, selected = index == selectedIndex)
        },
        onItemClick = { item ->
            options.getOrNull(item.value)?.second?.invoke()
            onDismissRequest()
        },
    )
}
