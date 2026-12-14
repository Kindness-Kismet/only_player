package one.only.player.settings.screens.appearance

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.only.player.core.common.AppLanguageManager
import one.only.player.core.common.AppThemeMode
import one.only.player.core.common.AppThemeModeManager
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.AppPaletteStyle
import one.only.player.core.model.AppScale
import one.only.player.core.model.ApplicationPreferences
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

@HiltViewModel
class AppearancePreferencesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val uiStateInternal = MutableStateFlow(
        AppearancePreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value,
        ),
    )
    val uiState = uiStateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                uiStateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    fun onEvent(event: AppearancePreferencesEvent) {
        when (event) {
            is AppearancePreferencesEvent.ShowDialog -> showDialog(event.value)
            is AppearancePreferencesEvent.UpdateThemeConfig -> updateThemeConfig(event.themeConfig)
            is AppearancePreferencesEvent.UpdateDesignSystem -> updateDesignSystem(event.designSystem)
            is AppearancePreferencesEvent.UpdateCouiColorMode -> updateCouiColorMode(event.couiColorMode)
            is AppearancePreferencesEvent.UpdateCouiMaterialStyle -> updateCouiMaterialStyle(event.couiMaterialStyle)
            is AppearancePreferencesEvent.UpdateAppLanguage -> updateAppLanguage(event.languageTag)
            is AppearancePreferencesEvent.UpdateAppScale -> updateAppScale(event.scale)
            is AppearancePreferencesEvent.UpdateColorSource -> updateColorSource(event.colorSource)
            is AppearancePreferencesEvent.UpdateSeedColor -> updateSeedColor(event.seedColor)
            is AppearancePreferencesEvent.UpdatePaletteStyle -> updatePaletteStyle(event.paletteStyle)
            AppearancePreferencesEvent.ToggleNavigateHomeOnTitleLongPress -> toggleNavigateHomeOnTitleLongPress()
            is AppearancePreferencesEvent.UpdateMaterial3TopBarStyle -> updateMaterial3TopBarStyle(event.style)
            is AppearancePreferencesEvent.UpdateMaterial3NavigationBarStyle -> updateMaterial3NavigationBarStyle(event.style)
            is AppearancePreferencesEvent.UpdateMiuixColorMode -> updateMiuixColorMode(event.miuixColorMode)
            is AppearancePreferencesEvent.UpdateTopBarStyle -> updateTopBarStyle(event.style)
            is AppearancePreferencesEvent.UpdateNavigationBarStyle -> updateNavigationBarStyle(event.style)
            is AppearancePreferencesEvent.UpdateHyperOsBottomBarWidth -> updateHyperOsBottomBarWidth(event.percent)
            is AppearancePreferencesEvent.UpdateHyperOsBottomBarHeight -> updateHyperOsBottomBarHeight(event.heightDp)
            AppearancePreferencesEvent.ToggleBlurNavigationBar -> toggleBlurNavigationBar()
            AppearancePreferencesEvent.ToggleBlurTopBar -> toggleBlurTopBar()
            AppearancePreferencesEvent.ToggleShowCloudTab -> toggleShowCloudTab()
            is AppearancePreferencesEvent.ToggleEnablePredictiveBack -> {
                toggleEnablePredictiveBack(event.isEnabled, event.onApplied)
            }
        }
    }

    private fun showDialog(value: AppearancePreferenceDialog?) {
        uiStateInternal.update {
            it.copy(showDialog = value)
        }
    }

    private fun updateThemeConfig(themeConfig: ThemeConfig) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(themeConfig = themeConfig)
            }
            AppThemeModeManager.applyToCurrent(
                context = context,
                mode = themeConfig.toAppThemeMode(),
            )
        }
    }

    private fun updateDesignSystem(designSystem: DesignSystem) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(designSystem = designSystem)
            }
        }
    }

    private fun updateCouiColorMode(couiColorMode: CouiColorMode) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(couiColorMode = couiColorMode)
            }
        }
    }

    private fun updateCouiMaterialStyle(couiMaterialStyle: CouiMaterialStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(couiMaterialStyle = couiMaterialStyle)
            }
        }
    }

    private fun updateAppLanguage(languageTag: String) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(appLanguage = languageTag)
            }
            AppLanguageManager.applyToCurrent(languageTag)
        }
    }

    private fun updateColorSource(colorSource: ColorSource) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(colorSource = colorSource)
            }
        }
    }

    private fun updateSeedColor(seedColor: Long) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(seedColor = seedColor)
            }
        }
    }

    private fun updatePaletteStyle(paletteStyle: AppPaletteStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(paletteStyle = paletteStyle)
            }
        }
    }

    private fun updateAppScale(scale: Float) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(appScale = AppScale.quantize(scale))
            }
        }
    }

    private fun toggleNavigateHomeOnTitleLongPress() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    shouldNavigateHomeOnTitleLongPress = !it.shouldNavigateHomeOnTitleLongPress,
                )
            }
        }
    }

    private fun updateMaterial3TopBarStyle(style: Material3TopBarStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { it.copy(material3TopBarStyle = style) }
        }
    }

    private fun updateMaterial3NavigationBarStyle(style: Material3NavigationBarStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { it.copy(material3NavigationBarStyle = style) }
        }
    }

    private fun updateMiuixColorMode(miuixColorMode: MiuixColorMode) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(miuixColorMode = miuixColorMode)
            }
        }
    }

    private fun updateTopBarStyle(style: TopBarStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { it.copy(topBarStyle = style) }
        }
    }

    private fun updateHyperOsBottomBarWidth(percent: Int) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(hyperOsBottomBarWidthPercent = percent.coerceIn(HyperOsBottomBarDefaults.widthPercentRange))
            }
        }
    }

    private fun updateHyperOsBottomBarHeight(heightDp: Int) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(hyperOsBottomBarHeightDp = heightDp.coerceIn(HyperOsBottomBarDefaults.heightDpRange))
            }
        }
    }

    private fun updateNavigationBarStyle(style: NavigationBarStyle) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(navigationBarStyle = style)
            }
        }
    }

    private fun toggleBlurNavigationBar() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(
                    shouldBlurNavigationBar = !it.shouldBlurNavigationBar,
                )
            }
        }
    }

    private fun toggleBlurTopBar() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(shouldBlurTopBar = !it.shouldBlurTopBar)
            }
        }
    }

    private fun toggleShowCloudTab() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(shouldShowCloudTab = !it.shouldShowCloudTab)
            }
        }
    }

    private fun toggleEnablePredictiveBack(
        isEnabled: Boolean,
        onApplied: () -> Unit,
    ) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(shouldEnablePredictiveBack = isEnabled)
            }
            onApplied()
        }
    }
}

@Stable
data class AppearancePreferencesUiState(
    val showDialog: AppearancePreferenceDialog? = null,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
)

private fun ThemeConfig.toAppThemeMode(): AppThemeMode = when (this) {
    ThemeConfig.SYSTEM -> AppThemeMode.FOLLOW_SYSTEM
    ThemeConfig.OFF -> AppThemeMode.LIGHT
    ThemeConfig.ON -> AppThemeMode.DARK
}

sealed interface AppearancePreferencesEvent {
    data class ShowDialog(val value: AppearancePreferenceDialog?) : AppearancePreferencesEvent
    data class UpdateThemeConfig(val themeConfig: ThemeConfig) : AppearancePreferencesEvent
    data class UpdateDesignSystem(val designSystem: DesignSystem) : AppearancePreferencesEvent
    data class UpdateCouiColorMode(val couiColorMode: CouiColorMode) : AppearancePreferencesEvent
    data class UpdateCouiMaterialStyle(val couiMaterialStyle: CouiMaterialStyle) : AppearancePreferencesEvent
    data class UpdateAppLanguage(val languageTag: String) : AppearancePreferencesEvent
    data class UpdateAppScale(val scale: Float) : AppearancePreferencesEvent
    data class UpdateColorSource(val colorSource: ColorSource) : AppearancePreferencesEvent
    data class UpdateSeedColor(val seedColor: Long) : AppearancePreferencesEvent
    data class UpdatePaletteStyle(val paletteStyle: AppPaletteStyle) : AppearancePreferencesEvent
    data object ToggleNavigateHomeOnTitleLongPress : AppearancePreferencesEvent
    data class UpdateMaterial3TopBarStyle(val style: Material3TopBarStyle) : AppearancePreferencesEvent
    data class UpdateMaterial3NavigationBarStyle(val style: Material3NavigationBarStyle) : AppearancePreferencesEvent
    data class UpdateMiuixColorMode(val miuixColorMode: MiuixColorMode) : AppearancePreferencesEvent
    data class UpdateTopBarStyle(val style: TopBarStyle) : AppearancePreferencesEvent
    data class UpdateNavigationBarStyle(val style: NavigationBarStyle) : AppearancePreferencesEvent
    data class UpdateHyperOsBottomBarWidth(val percent: Int) : AppearancePreferencesEvent
    data class UpdateHyperOsBottomBarHeight(val heightDp: Int) : AppearancePreferencesEvent
    data object ToggleBlurNavigationBar : AppearancePreferencesEvent
    data object ToggleBlurTopBar : AppearancePreferencesEvent
    data object ToggleShowCloudTab : AppearancePreferencesEvent
    data class ToggleEnablePredictiveBack(
        val isEnabled: Boolean,
        val onApplied: () -> Unit,
    ) : AppearancePreferencesEvent
}

sealed interface AppearancePreferenceDialog {
    data object Theme : AppearancePreferenceDialog
    data object DesignSystem : AppearancePreferenceDialog
    data object CouiColorMode : AppearancePreferenceDialog
    data object CouiMaterialStyle : AppearancePreferenceDialog
    data object ColorSource : AppearancePreferenceDialog
    data object SeedColor : AppearancePreferenceDialog
    data object PaletteStyle : AppearancePreferenceDialog
    data object AppLanguage : AppearancePreferenceDialog
    data object Material3TopBarStyle : AppearancePreferenceDialog
    data object Material3NavigationBarStyle : AppearancePreferenceDialog
    data object MiuixColorMode : AppearancePreferenceDialog
    data object TopBarStyle : AppearancePreferenceDialog
    data object NavigationBarStyle : AppearancePreferenceDialog
}
