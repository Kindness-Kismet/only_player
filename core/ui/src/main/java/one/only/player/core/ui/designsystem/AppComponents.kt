package one.only.player.core.ui.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.components.AppDialogComponents
import one.only.player.core.ui.components.AppIconButtonComponents
import one.only.player.core.ui.components.AppLegacySliderComponents
import one.only.player.core.ui.components.AppLegacySwitchComponents
import one.only.player.core.ui.components.AppLegacyToggleComponents
import one.only.player.core.ui.components.AppListComponents
import one.only.player.core.ui.components.AppPreferenceComponents
import one.only.player.core.ui.components.AppRadioComponents
import one.only.player.core.ui.components.AppScaffoldComponents
import one.only.player.core.ui.components.AppSearchComponents
import one.only.player.core.ui.components.AppSwitchComponents
import one.only.player.core.ui.components.AppTopBarComponents
import one.only.player.core.ui.components.CouiDialogComponents
import one.only.player.core.ui.components.CouiIconButtonComponents
import one.only.player.core.ui.components.CouiLegacySliderComponents
import one.only.player.core.ui.components.CouiLegacySwitchComponents
import one.only.player.core.ui.components.CouiLegacyToggleComponents
import one.only.player.core.ui.components.CouiListComponents
import one.only.player.core.ui.components.CouiPreferenceComponents
import one.only.player.core.ui.components.CouiRadioComponents
import one.only.player.core.ui.components.CouiScaffoldComponents
import one.only.player.core.ui.components.CouiSearchComponents
import one.only.player.core.ui.components.CouiSwitchComponents
import one.only.player.core.ui.components.CouiTopBarComponents
import one.only.player.core.ui.components.Material3DialogComponents
import one.only.player.core.ui.components.Material3IconButtonComponents
import one.only.player.core.ui.components.Material3LegacySliderComponents
import one.only.player.core.ui.components.Material3LegacySwitchComponents
import one.only.player.core.ui.components.Material3LegacyToggleComponents
import one.only.player.core.ui.components.Material3ListComponents
import one.only.player.core.ui.components.Material3PreferenceComponents
import one.only.player.core.ui.components.Material3RadioComponents
import one.only.player.core.ui.components.Material3ScaffoldComponents
import one.only.player.core.ui.components.Material3SearchComponents
import one.only.player.core.ui.components.Material3SwitchComponents
import one.only.player.core.ui.components.Material3TopBarComponents
import one.only.player.core.ui.components.MiuixDialogComponents
import one.only.player.core.ui.components.MiuixIconButtonComponents
import one.only.player.core.ui.components.MiuixLegacySliderComponents
import one.only.player.core.ui.components.MiuixLegacySwitchComponents
import one.only.player.core.ui.components.MiuixLegacyToggleComponents
import one.only.player.core.ui.components.MiuixListComponents
import one.only.player.core.ui.components.MiuixPreferenceComponents
import one.only.player.core.ui.components.MiuixRadioComponents
import one.only.player.core.ui.components.MiuixScaffoldComponents
import one.only.player.core.ui.components.MiuixSearchComponents
import one.only.player.core.ui.components.MiuixSwitchComponents
import one.only.player.core.ui.components.MiuixTopBarComponents
import one.only.player.core.ui.designsystem.components.AppButtonComponents
import one.only.player.core.ui.designsystem.components.AppChipComponents
import one.only.player.core.ui.designsystem.components.AppColorComponents
import one.only.player.core.ui.designsystem.components.AppPageLayoutComponents
import one.only.player.core.ui.designsystem.components.AppPreferenceRowComponents
import one.only.player.core.ui.designsystem.components.AppPrimitiveComponents
import one.only.player.core.ui.designsystem.components.AppPullToRefreshComponents
import one.only.player.core.ui.designsystem.components.AppScrollBehaviorComponents
import one.only.player.core.ui.designsystem.components.AppSliderComponents
import one.only.player.core.ui.designsystem.components.AppTabRowComponents
import one.only.player.core.ui.designsystem.components.AppTextComponents
import one.only.player.core.ui.designsystem.components.AppTextFieldComponents
import one.only.player.core.ui.designsystem.components.CouiButtonComponents
import one.only.player.core.ui.designsystem.components.CouiChipComponents
import one.only.player.core.ui.designsystem.components.CouiColorComponents
import one.only.player.core.ui.designsystem.components.CouiPageLayoutComponents
import one.only.player.core.ui.designsystem.components.CouiPreferenceRowComponents
import one.only.player.core.ui.designsystem.components.CouiPrimitiveComponents
import one.only.player.core.ui.designsystem.components.CouiPullToRefreshComponents
import one.only.player.core.ui.designsystem.components.CouiScrollBehaviorComponents
import one.only.player.core.ui.designsystem.components.CouiSliderComponents
import one.only.player.core.ui.designsystem.components.CouiTabRowComponents
import one.only.player.core.ui.designsystem.components.CouiTextComponents
import one.only.player.core.ui.designsystem.components.CouiTextFieldComponents
import one.only.player.core.ui.designsystem.components.Material3ButtonComponents
import one.only.player.core.ui.designsystem.components.Material3ChipComponents
import one.only.player.core.ui.designsystem.components.Material3ColorComponents
import one.only.player.core.ui.designsystem.components.Material3PageLayoutComponents
import one.only.player.core.ui.designsystem.components.Material3PreferenceRowComponents
import one.only.player.core.ui.designsystem.components.Material3PrimitiveComponents
import one.only.player.core.ui.designsystem.components.Material3PullToRefreshComponents
import one.only.player.core.ui.designsystem.components.Material3ScrollBehaviorComponents
import one.only.player.core.ui.designsystem.components.Material3SliderComponents
import one.only.player.core.ui.designsystem.components.Material3TabRowComponents
import one.only.player.core.ui.designsystem.components.Material3TextComponents
import one.only.player.core.ui.designsystem.components.Material3TextFieldComponents
import one.only.player.core.ui.designsystem.components.MiuixButtonComponents
import one.only.player.core.ui.designsystem.components.MiuixChipComponents
import one.only.player.core.ui.designsystem.components.MiuixColorComponents
import one.only.player.core.ui.designsystem.components.MiuixPageLayoutComponents
import one.only.player.core.ui.designsystem.components.MiuixPreferenceRowComponents
import one.only.player.core.ui.designsystem.components.MiuixPrimitiveComponents
import one.only.player.core.ui.designsystem.components.MiuixPullToRefreshComponents
import one.only.player.core.ui.designsystem.components.MiuixScrollBehaviorComponents
import one.only.player.core.ui.designsystem.components.MiuixSliderComponents
import one.only.player.core.ui.designsystem.components.MiuixTabRowComponents
import one.only.player.core.ui.designsystem.components.MiuixTextComponents
import one.only.player.core.ui.designsystem.components.MiuixTextFieldComponents

// 设计系统组件集合：每套设计系统实现一份，集中映射
@Immutable
class AppComponents(
    val text: AppTextComponents,
    val primitives: AppPrimitiveComponents,
    val colors: AppColorComponents,
    val iconButton: AppIconButtonComponents,
    val button: AppButtonComponents,
    val switch: AppSwitchComponents,
    val slider: AppSliderComponents,
    val textField: AppTextFieldComponents,
    val tabRow: AppTabRowComponents,
    val chip: AppChipComponents,
    val scrollBehavior: AppScrollBehaviorComponents,
    val scaffold: AppScaffoldComponents,
    val topAppBar: AppTopBarComponents,
    val pageLayout: AppPageLayoutComponents,
    val preferenceRow: AppPreferenceRowComponents,
    val preference: AppPreferenceComponents,
    val search: AppSearchComponents,
    val dialog: AppDialogComponents,
    val radio: AppRadioComponents,
    val legacySwitch: AppLegacySwitchComponents,
    val legacySlider: AppLegacySliderComponents,
    val legacyToggle: AppLegacyToggleComponents,
    val list: AppListComponents,
    val pullToRefresh: AppPullToRefreshComponents,
)

val LocalAppComponents = staticCompositionLocalOf { MiuixComponents }

internal val MiuixComponents = AppComponents(
    text = MiuixTextComponents,
    primitives = MiuixPrimitiveComponents,
    colors = MiuixColorComponents,
    iconButton = MiuixIconButtonComponents,
    button = MiuixButtonComponents,
    switch = MiuixSwitchComponents,
    slider = MiuixSliderComponents,
    textField = MiuixTextFieldComponents,
    tabRow = MiuixTabRowComponents,
    chip = MiuixChipComponents,
    scrollBehavior = MiuixScrollBehaviorComponents,
    scaffold = MiuixScaffoldComponents,
    topAppBar = MiuixTopBarComponents,
    pageLayout = MiuixPageLayoutComponents,
    preferenceRow = MiuixPreferenceRowComponents,
    preference = MiuixPreferenceComponents,
    search = MiuixSearchComponents,
    dialog = MiuixDialogComponents,
    radio = MiuixRadioComponents,
    legacySwitch = MiuixLegacySwitchComponents,
    legacySlider = MiuixLegacySliderComponents,
    legacyToggle = MiuixLegacyToggleComponents,
    list = MiuixListComponents,
    pullToRefresh = MiuixPullToRefreshComponents,
)

internal val CouiComponents = AppComponents(
    text = CouiTextComponents,
    primitives = CouiPrimitiveComponents,
    colors = CouiColorComponents,
    iconButton = CouiIconButtonComponents,
    button = CouiButtonComponents,
    switch = CouiSwitchComponents,
    slider = CouiSliderComponents,
    textField = CouiTextFieldComponents,
    tabRow = CouiTabRowComponents,
    chip = CouiChipComponents,
    scrollBehavior = CouiScrollBehaviorComponents,
    scaffold = CouiScaffoldComponents,
    topAppBar = CouiTopBarComponents,
    pageLayout = CouiPageLayoutComponents,
    preferenceRow = CouiPreferenceRowComponents,
    preference = CouiPreferenceComponents,
    search = CouiSearchComponents,
    dialog = CouiDialogComponents,
    radio = CouiRadioComponents,
    legacySwitch = CouiLegacySwitchComponents,
    legacySlider = CouiLegacySliderComponents,
    legacyToggle = CouiLegacyToggleComponents,
    list = CouiListComponents,
    pullToRefresh = CouiPullToRefreshComponents,
)

// MATERIAL3 全部控件域用 Material3 实现，与 MIUIX / COUI 互不混用
internal val Material3Components = AppComponents(
    text = Material3TextComponents,
    primitives = Material3PrimitiveComponents,
    colors = Material3ColorComponents,
    iconButton = Material3IconButtonComponents,
    button = Material3ButtonComponents,
    switch = Material3SwitchComponents,
    slider = Material3SliderComponents,
    textField = Material3TextFieldComponents,
    tabRow = Material3TabRowComponents,
    chip = Material3ChipComponents,
    scrollBehavior = Material3ScrollBehaviorComponents,
    scaffold = Material3ScaffoldComponents,
    topAppBar = Material3TopBarComponents,
    pageLayout = Material3PageLayoutComponents,
    preferenceRow = Material3PreferenceRowComponents,
    preference = Material3PreferenceComponents,
    search = Material3SearchComponents,
    dialog = Material3DialogComponents,
    radio = Material3RadioComponents,
    legacySwitch = Material3LegacySwitchComponents,
    legacySlider = Material3LegacySliderComponents,
    legacyToggle = Material3LegacyToggleComponents,
    list = Material3ListComponents,
    pullToRefresh = Material3PullToRefreshComponents,
)

// 设计系统到实现集合的唯一映射，新增设计系统只需在这里加一行
fun componentsOf(designSystem: DesignSystem): AppComponents = when (designSystem) {
    DesignSystem.MATERIAL3 -> Material3Components
    DesignSystem.MIUIX -> MiuixComponents
    DesignSystem.COUI -> CouiComponents
}
