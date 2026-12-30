package one.only.player.settings.screens.subtitle

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.nio.charset.Charset
import java.util.Locale
import kotlin.math.roundToInt
import one.only.player.core.common.extensions.toDocumentTreeRootUri
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.model.Font
import one.only.player.core.model.OnlineSubtitleLanguageFilter
import one.only.player.core.model.OnlineSubtitleProvider
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleColor
import one.only.player.core.model.SubtitleDirectoryStatus
import one.only.player.core.model.SubtitleEdgeStyle
import one.only.player.core.model.SubtitleFontLibrary
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppPopupMenuItem
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppSwitch
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.OptionsDialogEmptyState
import one.only.player.core.ui.components.OptionsDialogSearchField
import one.only.player.core.ui.components.PageContentTopPadding
import one.only.player.core.ui.components.PopupMenuPreferenceItem
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.PreferenceSlider
import one.only.player.core.ui.components.PreferenceSwitch
import one.only.player.core.ui.components.PresetDeleteOptionRow
import one.only.player.core.ui.components.RadioTextButton
import one.only.player.core.ui.components.ResetIconButton
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.SubtitleDirectorySettings
import one.only.player.core.ui.components.SubtitleSearchSettings
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.SubtitleStylePolicy
import one.only.player.core.ui.components.TvInitialFocusColumn
import one.only.player.core.ui.components.label
import one.only.player.core.ui.components.matchesOptionSearch
import one.only.player.core.ui.components.shouldShowOptionsSearch
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.label
import one.only.player.core.ui.extensions.withBottomFallback
import one.only.player.settings.composables.OptionsDialog
import one.only.player.settings.composables.SettingsPreviewButton
import one.only.player.settings.composables.SettingsResetButton
import one.only.player.settings.composables.SettingsSectionTitle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PAGE_KEY_MAIN = "subtitle_main"
private const val PAGE_KEY_ADD_SOURCE = "subtitle_add_source"

private val SUBTITLE_TEXT_SIZE_RANGE =
    PlayerPreferences.MIN_SUBTITLE_TEXT_SIZE..PlayerPreferences.MAX_SUBTITLE_TEXT_SIZE
private val SUBTITLE_SCALE_RANGE =
    PlayerPreferences.MIN_SUBTITLE_SCALE..PlayerPreferences.MAX_SUBTITLE_SCALE
private val SUBTITLE_OUTLINE_THICKNESS_RANGE =
    PlayerPreferences.MIN_SUBTITLE_OUTLINE_THICKNESS..PlayerPreferences.MAX_SUBTITLE_OUTLINE_THICKNESS
private val SUBTITLE_SHADOW_STRENGTH_RANGE =
    PlayerPreferences.MIN_SUBTITLE_SHADOW_STRENGTH..PlayerPreferences.MAX_SUBTITLE_SHADOW_STRENGTH
private val SUBTITLE_POSITION_RANGE =
    PlayerPreferences.MIN_SUBTITLE_BOTTOM_PADDING_FRACTION..PlayerPreferences.MAX_SUBTITLE_BOTTOM_PADDING_FRACTION

private sealed interface SubtitlePreferenceDialog {
    data object PreferredLanguage : SubtitlePreferenceDialog
    data object TextEncoding : SubtitlePreferenceDialog
    data object SearchLanguage : SubtitlePreferenceDialog
    data object Font : SubtitlePreferenceDialog
    data class ConfirmRemoveFont(val id: String) : SubtitlePreferenceDialog
    data object ConfirmResetStyle : SubtitlePreferenceDialog
}

@Composable
fun SubtitlePreferencesScreen(
    onNavigateUp: () -> Unit,
    viewModel: SubtitlePreferencesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isAddingSource by rememberSaveable { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<SubtitlePreferenceDialog?>(null) }
    val context = LocalContext.current
    val holder = rememberSaveableStateHolder()
    val fontPicker = rememberLauncherForActivityResult(OpenMultipleDocuments(), viewModel::importFonts)
    val fontDirectoryPicker = rememberLauncherForActivityResult(OpenDocumentTree(), viewModel::importFontDirectory)
    val subtitleDirectoryPicker = rememberLauncherForActivityResult(OpenDocumentTree(), viewModel::selectDirectory)

    fun back() {
        if (isAddingSource) {
            holder.removeState(PAGE_KEY_ADD_SOURCE)
            isAddingSource = false
        } else {
            onNavigateUp()
        }
    }

    BackHandler(enabled = isAddingSource) { back() }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.refreshDirectory()
    }

    val pageKey = if (isAddingSource) PAGE_KEY_ADD_SOURCE else PAGE_KEY_MAIN
    val titleRes = if (isAddingSource) R.string.subtitle_add_source else R.string.subtitle

    // 每个页面独立持有滚动与顶栏折叠状态，切换子页时状态互不串扰。
    holder.SaveableStateProvider(pageKey) {
        val scrollBehavior = MiuixScrollBehavior()
        val scrollState = rememberScrollState()

        AppScaffold(
            topBar = {
                AppTopAppBar(
                    title = stringResource(titleRes),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        AppIconButton(
                            onClick = ::back,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .testTag("button_subtitle_back"),
                        ) {
                            MiuixIcon(
                                imageVector = AppIcons.ArrowBack,
                                contentDescription = stringResource(R.string.navigate_up),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    },
                    actions = {
                        if (!isAddingSource) {
                            SettingsPreviewButton(
                                description = stringResource(R.string.subtitle_sample_preview),
                                testTag = "btn_preview_subtitle_style",
                            ) {
                                SubtitleSplitContrastPreview(state.preferences, state.typeface)
                            }
                            SettingsResetButton(
                                description = stringResource(R.string.subtitle_reset_style),
                                testTag = "btn_reset_subtitle_style",
                                onClick = { activeDialog = SubtitlePreferenceDialog.ConfirmResetStyle },
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            val contentPadding = innerPadding.withBottomFallback()
            Box(modifier = Modifier.fillMaxSize()) {
                TvInitialFocusColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .verticalScroll(state = scrollState)
                        .padding(contentPadding)
                        .padding(top = PageContentTopPadding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
                ) {
                    if (isAddingSource) {
                        SettingsSectionTitle(stringResource(R.string.subtitle_search_custom))
                        SubtitleSearchSettings(
                            page = SubtitleSettingsPage.SOURCE_ADD,
                            preferences = state.preferences.onlineSubtitleSearchPreferences,
                            onNavigate = {},
                            onLanguageChange = {},
                            onProviderToggle = {},
                            onCustomSourcesChange = viewModel::updateCustomSources,
                            onSourceAdded = ::back,
                        )
                    } else {
                        SettingsSectionTitle(stringResource(R.string.settings_section_subtitle_files))
                        SubtitleDirectorySection(
                            preferences = state.preferences,
                            status = state.directoryStatus,
                            onPreferencesChange = viewModel::updateLoading,
                            onChooseDirectory = {
                                val rootUri = state.preferences.subtitleDirectory.uri?.toUri()?.toDocumentTreeRootUri()
                                subtitleDirectoryPicker.launch(rootUri)
                            },
                        )
                        SettingsSectionTitle(stringResource(R.string.subtitle_loading))
                        SubtitleLoadingSection(
                            preferences = state.preferences,
                            onPreferencesChange = viewModel::updateLoading,
                            onOpenLanguageDialog = { activeDialog = SubtitlePreferenceDialog.PreferredLanguage },
                            onOpenEncodingDialog = { activeDialog = SubtitlePreferenceDialog.TextEncoding },
                        )
                        SettingsSectionTitle(stringResource(R.string.settings_section_subtitle_search))
                        SubtitleSearchSection(
                            preferences = state.preferences,
                            onOpenSearchLanguageDialog = { activeDialog = SubtitlePreferenceDialog.SearchLanguage },
                            onProviderToggle = viewModel::toggleProvider,
                            onCustomSourcesChange = viewModel::updateCustomSources,
                            onAddSource = { isAddingSource = true },
                        )
                        SubtitleStyleSectionContent(
                            state = state,
                            onStyleChange = viewModel::updateStyle,
                            onOpenFontDialog = { activeDialog = SubtitlePreferenceDialog.Font },
                            onImportFonts = { fontPicker.launch(arrayOf("*/*")) },
                            onImportDirectory = { fontDirectoryPicker.launch(null) },
                            onOpenSystemCaptionSettings = {
                                context.startActivity(Intent(Settings.ACTION_CAPTIONING_SETTINGS))
                            },
                        )
                    }
                }
                AppVerticalScrollbar(
                    state = scrollState,
                    contentPadding = contentPadding,
                )
            }
        }
    }

    SubtitlePreferencesDialogs(
        activeDialog = activeDialog,
        state = state,
        onDismiss = { activeDialog = null },
        onShowDialog = { activeDialog = it },
        onUpdateLoading = viewModel::updateLoading,
        onUpdateSearchLanguage = viewModel::updateSearchLanguage,
        onSelectFont = viewModel::selectFont,
        onRemoveFont = viewModel::removeFont,
        onResetStyle = viewModel::resetStyle,
    )
}

@Composable
private fun SubtitleDirectorySection(
    preferences: PlayerPreferences,
    status: SubtitleDirectoryStatus?,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onChooseDirectory: () -> Unit,
) {
    SubtitleDirectorySettings(
        preferences = preferences,
        status = status,
        onPreferencesChange = onPreferencesChange,
        onChooseDirectory = onChooseDirectory,
    )
}

@Composable
private fun SubtitleLoadingSection(
    preferences: PlayerPreferences,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onOpenLanguageDialog: () -> Unit,
    onOpenEncodingDialog: () -> Unit,
) {
    val languageDescription = preferences.preferredSubtitleLanguage
        .takeIf(String::isNotBlank)
        ?.let { Locale.forLanguageTag(it).displayLanguage }
        ?: stringResource(R.string.none)

    PreferenceGroup {
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_subtitle_auto_load"),
            title = stringResource(R.string.subtitle_auto_load),
            icon = AppIcons.Magic,
            isChecked = preferences.isSubtitleAutoLoadEnabled,
            onClick = {
                onPreferencesChange(preferences.copy(isSubtitleAutoLoadEnabled = !preferences.isSubtitleAutoLoadEnabled))
            },
        )
        ClickablePreferenceItem(
            modifier = Modifier.testTag("item_settings_subtitle_language"),
            title = stringResource(R.string.preferred_subtitle_lang),
            value = languageDescription,
            icon = AppIcons.Language,
            isEnabled = preferences.isSubtitleAutoLoadEnabled,
            onClick = onOpenLanguageDialog,
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_subtitle_remember_track"),
            title = stringResource(R.string.remember_subtitle_track),
            icon = AppIcons.Bookmark,
            isChecked = preferences.shouldRememberSubtitleTrack,
            onClick = {
                onPreferencesChange(preferences.copy(shouldRememberSubtitleTrack = !preferences.shouldRememberSubtitleTrack))
            },
        )
        ClickablePreferenceItem(
            modifier = Modifier.testTag("item_settings_subtitle_encoding"),
            title = stringResource(R.string.subtitle_text_encoding),
            value = preferences.subtitleTextEncoding.ifBlank { stringResource(R.string.subtitle_encoding_auto) },
            icon = AppIcons.Code,
            onClick = onOpenEncodingDialog,
        )
    }
}

@Composable
private fun SubtitleSearchSection(
    preferences: PlayerPreferences,
    onOpenSearchLanguageDialog: () -> Unit,
    onProviderToggle: (OnlineSubtitleProvider) -> Unit,
    onCustomSourcesChange: (List<CustomSubtitleSource>) -> Unit,
    onAddSource: () -> Unit,
) {
    val searchPrefs = preferences.onlineSubtitleSearchPreferences
    val builtInProviders = remember {
        OnlineSubtitleProvider.entries.filter { it != OnlineSubtitleProvider.CUSTOM }
    }

    PreferenceGroup {
        ClickablePreferenceItem(
            modifier = Modifier.testTag("btn_online_subtitle_language"),
            title = stringResource(R.string.online_subtitle_search_language),
            value = searchPrefs.languageFilter.label(),
            icon = AppIcons.Translate,
            onClick = onOpenSearchLanguageDialog,
        )
        builtInProviders.forEach { provider ->
            PreferenceSwitch(
                modifier = Modifier.testTag("switch_online_subtitle_provider_${provider.name.lowercase()}"),
                title = provider.label(),
                icon = AppIcons.Server,
                isChecked = provider in searchPrefs.providers,
                onClick = { onProviderToggle(provider) },
            )
        }
        searchPrefs.customSources.forEach { source ->
            CustomSubtitleSourceRow(
                source = source,
                onToggle = {
                    val updated = searchPrefs.customSources.map {
                        if (it.id == source.id) it.copy(isEnabled = !it.isEnabled) else it
                    }
                    onCustomSourcesChange(updated)
                },
                onRemove = {
                    onCustomSourcesChange(searchPrefs.customSources.filterNot { it.id == source.id })
                },
            )
        }
        ClickablePreferenceItem(
            modifier = Modifier.testTag("btn_add_subtitle_source"),
            title = stringResource(R.string.subtitle_add_source),
            icon = AppIcons.Add,
            onClick = onAddSource,
        )
    }
}

@Composable
private fun CustomSubtitleSourceRow(
    source: CustomSubtitleSource,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val removeDescription = stringResource(R.string.subtitle_remove_source)
    val colorScheme = MiuixTheme.colorScheme
    BasicComponent(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("switch_subtitle_source_${source.id}"),
        title = source.name,
        startAction = {
            MiuixIcon(
                imageVector = AppIcons.Server,
                contentDescription = null,
                modifier = Modifier.padding(end = 12.dp),
                tint = colorScheme.onBackground,
            )
        },
        onClick = onToggle,
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppSwitch(
                    isChecked = source.isEnabled,
                    onCheckedChange = { onToggle() },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .testTag("btn_remove_subtitle_source_${source.id}")
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onBackground.copy(alpha = 0.08f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onRemove,
                        )
                        .semantics { contentDescription = removeDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(
                        modifier = Modifier.size(18.dp),
                        imageVector = AppIcons.Delete,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        },
    )
}

@Composable
private fun SubtitleStyleSectionContent(
    state: SubtitlePreferencesUiState,
    onStyleChange: (PlayerPreferences) -> Unit,
    onOpenFontDialog: () -> Unit,
    onImportFonts: () -> Unit,
    onImportDirectory: () -> Unit,
    onOpenSystemCaptionSettings: () -> Unit,
) {
    val preferences = state.preferences
    val bottomPaddingFraction = preferences.subtitleBottomPaddingFraction
        .coerceIn(SUBTITLE_POSITION_RANGE)
        .roundToStep(PlayerPreferences.SUBTITLE_BOTTOM_PADDING_FRACTION_STEP)

    Column(verticalArrangement = Arrangement.spacedBy(SettingsGroupGap)) {
        SettingsSectionTitle(stringResource(R.string.subtitle_style_source))
        SubtitleStylePolicy(preferences, onStyleChange)

        if (preferences.shouldUseSystemCaptionStyle) {
            SettingsSectionTitle(stringResource(R.string.system_caption_style))
            PreferenceGroup {
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_open_system_caption_settings"),
                    title = stringResource(R.string.subtitle_open_system_style),
                    icon = AppIcons.Settings,
                    onClick = onOpenSystemCaptionSettings,
                )
            }
        } else {
            SettingsSectionTitle(stringResource(R.string.settings_section_font_size))
            PreferenceGroup {
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_fonts"),
                    title = stringResource(R.string.subtitle_font),
                    value = state.fontLibrary.selectedFont?.name ?: preferences.subtitleFont.label(),
                    icon = AppIcons.Font,
                    isEnabled = !state.isBusy,
                    onClick = onOpenFontDialog,
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_import_subtitle_fonts"),
                    title = stringResource(R.string.external_subtitle_font_import),
                    description = stringResource(R.string.subtitle_font_incremental_hint),
                    icon = AppIcons.Add,
                    isEnabled = !state.isBusy,
                    onClick = onImportFonts,
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_import_subtitle_font_directory"),
                    title = stringResource(R.string.subtitle_import_font_directory),
                    icon = AppIcons.Folder,
                    isEnabled = !state.isBusy,
                    onClick = onImportDirectory,
                )
                PreferenceSwitch(
                    modifier = Modifier.testTag("switch_settings_subtitle_bold"),
                    title = stringResource(R.string.subtitle_text_bold),
                    description = stringResource(R.string.subtitle_text_bold_desc),
                    icon = AppIcons.Bold,
                    isChecked = preferences.shouldUseBoldSubtitleText,
                    onClick = {
                        onStyleChange(preferences.copy(shouldUseBoldSubtitleText = !preferences.shouldUseBoldSubtitleText))
                    },
                )
                PreferenceSlider(
                    modifier = Modifier.testTag("item_settings_subtitle_size"),
                    title = stringResource(R.string.subtitle_text_size),
                    description = preferences.subtitleTextSize.toDisplayText(),
                    icon = AppIcons.FontSize,
                    value = preferences.subtitleTextSize,
                    valueRange = SUBTITLE_TEXT_SIZE_RANGE,
                    onValueChange = {
                        onStyleChange(preferences.copy(subtitleTextSize = it.roundToStep(PlayerPreferences.SUBTITLE_TEXT_SIZE_STEP)))
                    },
                    trailingContent = {
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_reset_settings_subtitle_size"),
                            contentDescription = stringResource(R.string.reset_subtitle_text_size),
                            onClick = {
                                onStyleChange(preferences.copy(subtitleTextSize = PlayerPreferences.DEFAULT_SUBTITLE_TEXT_SIZE))
                            },
                        )
                    },
                )
            }

            SettingsSectionTitle(stringResource(R.string.subtitle_color_background))
            PreferenceGroup {
                PreferenceSwitch(
                    modifier = Modifier.testTag("switch_settings_subtitle_background"),
                    title = stringResource(R.string.subtitle_background),
                    description = stringResource(R.string.subtitle_background_desc),
                    icon = AppIcons.Background,
                    isChecked = preferences.shouldShowSubtitleBackground,
                    onClick = {
                        onStyleChange(preferences.copy(shouldShowSubtitleBackground = !preferences.shouldShowSubtitleBackground))
                    },
                )
                PopupMenuPreferenceItem(
                    modifier = Modifier.testTag("item_settings_subtitle_color"),
                    title = stringResource(R.string.subtitle_text_color),
                    value = preferences.subtitleColor.displayLabel(),
                    icon = AppIcons.PaintBucket,
                    menuItems = SubtitleColor.entries.map { color ->
                        AppPopupMenuItem(
                            text = color.displayLabel(),
                            testTag = "option_settings_subtitle_color_${color.name.lowercase()}",
                            isSelected = color == preferences.subtitleColor,
                            onClick = { onStyleChange(preferences.copy(subtitleColor = color)) },
                        )
                    },
                )
            }

            SettingsSectionTitle(stringResource(R.string.subtitle_position_scale))
            PreferenceGroup {
                PreferenceSlider(
                    modifier = Modifier.testTag("item_settings_subtitle_bottom_padding"),
                    title = stringResource(R.string.subtitle_position),
                    description = bottomPaddingFraction.toSubtitlePositionDisplayText(),
                    icon = AppIcons.Length,
                    value = bottomPaddingFraction,
                    valueRange = SUBTITLE_POSITION_RANGE,
                    onValueChange = { value ->
                        onStyleChange(
                            preferences.copy(
                                subtitleBottomPaddingFraction = value
                                    .coerceIn(SUBTITLE_POSITION_RANGE)
                                    .roundToStep(PlayerPreferences.SUBTITLE_BOTTOM_PADDING_FRACTION_STEP),
                            ),
                        )
                    },
                    trailingContent = {
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_reset_settings_subtitle_bottom_padding"),
                            contentDescription = stringResource(R.string.reset_subtitle_position),
                            onClick = {
                                onStyleChange(
                                    preferences.copy(
                                        subtitleBottomPaddingFraction = PlayerPreferences.DEFAULT_SUBTITLE_BOTTOM_PADDING_FRACTION,
                                    ),
                                )
                            },
                        )
                    },
                )
                PreferenceSlider(
                    modifier = Modifier.testTag("item_settings_subtitle_scale"),
                    title = stringResource(R.string.subtitle_scale),
                    description = preferences.subtitleScale.toSubtitleScaleDisplayText(),
                    icon = AppIcons.Scale,
                    value = preferences.subtitleScale,
                    valueRange = SUBTITLE_SCALE_RANGE,
                    onValueChange = {
                        onStyleChange(preferences.copy(subtitleScale = it.roundToStep(PlayerPreferences.SUBTITLE_SCALE_STEP)))
                    },
                    trailingContent = {
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_reset_settings_subtitle_scale"),
                            contentDescription = stringResource(R.string.reset_subtitle_scale),
                            onClick = {
                                onStyleChange(preferences.copy(subtitleScale = PlayerPreferences.DEFAULT_SUBTITLE_SCALE))
                            },
                        )
                    },
                )
            }

            SettingsSectionTitle(stringResource(R.string.settings_section_outline_shadow))
            PreferenceGroup {
                PopupMenuPreferenceItem(
                    modifier = Modifier.testTag("item_settings_subtitle_edge_style"),
                    title = stringResource(R.string.subtitle_edge_style),
                    value = preferences.subtitleEdgeStyle.displayLabel(),
                    icon = AppIcons.Style,
                    menuItems = SubtitleEdgeStyle.entries.map { style ->
                        AppPopupMenuItem(
                            text = style.displayLabel(),
                            testTag = "option_settings_subtitle_edge_style_${style.name.lowercase()}",
                            isSelected = style == preferences.subtitleEdgeStyle,
                            onClick = { onStyleChange(preferences.copy(subtitleEdgeStyle = style)) },
                        )
                    },
                )
                PreferenceSlider(
                    modifier = Modifier.testTag("item_settings_subtitle_outline_thickness"),
                    title = stringResource(R.string.subtitle_outline_thickness),
                    description = preferences.subtitleOutlineThickness.toDisplayText(),
                    icon = AppIcons.BorderOuter,
                    value = preferences.subtitleOutlineThickness,
                    valueRange = SUBTITLE_OUTLINE_THICKNESS_RANGE,
                    onValueChange = { onStyleChange(preferences.copy(subtitleOutlineThickness = it)) },
                    trailingContent = {
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_reset_settings_subtitle_outline_thickness"),
                            contentDescription = stringResource(R.string.reset_subtitle_outline_thickness),
                            onClick = {
                                onStyleChange(
                                    preferences.copy(
                                        subtitleOutlineThickness = PlayerPreferences.DEFAULT_SUBTITLE_OUTLINE_THICKNESS,
                                    ),
                                )
                            },
                        )
                    },
                )
                PreferenceSlider(
                    modifier = Modifier.testTag("item_settings_subtitle_shadow_strength"),
                    title = stringResource(R.string.subtitle_shadow_strength),
                    description = preferences.subtitleShadowStrength.toDisplayText(),
                    icon = AppIcons.Shadow,
                    value = preferences.subtitleShadowStrength,
                    valueRange = SUBTITLE_SHADOW_STRENGTH_RANGE,
                    onValueChange = { onStyleChange(preferences.copy(subtitleShadowStrength = it)) },
                    trailingContent = {
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_reset_settings_subtitle_shadow_strength"),
                            contentDescription = stringResource(R.string.reset_subtitle_shadow_strength),
                            onClick = {
                                onStyleChange(
                                    preferences.copy(
                                        subtitleShadowStrength = PlayerPreferences.DEFAULT_SUBTITLE_SHADOW_STRENGTH,
                                    ),
                                )
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SubtitlePreferencesDialogs(
    activeDialog: SubtitlePreferenceDialog?,
    state: SubtitlePreferencesUiState,
    onDismiss: () -> Unit,
    onShowDialog: (SubtitlePreferenceDialog) -> Unit,
    onUpdateLoading: (PlayerPreferences) -> Unit,
    onUpdateSearchLanguage: (OnlineSubtitleLanguageFilter) -> Unit,
    onSelectFont: (Font?, String?) -> Unit,
    onRemoveFont: (String) -> Unit,
    onResetStyle: () -> Unit,
) {
    val preferences = state.preferences
    val availableLocales = remember {
        Locale.getAvailableLocales()
            .filter { locale ->
                locale.language.isNotBlank() &&
                    locale.language != "und" &&
                    locale.displayLanguage.isNotBlank() &&
                    locale.displayLanguage != locale.language
            }
            .distinctBy { it.language }
            .sortedBy { it.displayLanguage }
    }
    val charsetEntries = stringArrayResource(R.array.charsets_list)
    val supportedCharsets = remember(charsetEntries) {
        charsetEntries.mapNotNull { entry ->
            val charset = entry.substringAfterLast('(', "").removeSuffix(")")
            if (charset.isBlank() || !Charset.isSupported(charset)) null else entry to charset
        }
    }

    AppDialogHost(dialog = activeDialog) { dialog ->
        when (dialog) {
            SubtitlePreferenceDialog.PreferredLanguage -> {
                val noneLabel = stringResource(R.string.none)
                val languageItems = remember(noneLabel, availableLocales) {
                    listOf(Triple(noneLabel, "", "item_subtitle_language_none")) +
                        availableLocales.map { Triple(it.displayLanguage, it.language, "item_subtitle_language_${it.language}") }
                }
                val showSearch = shouldShowOptionsSearch(languageItems.size)
                var searchQuery by rememberSaveable { mutableStateOf("") }
                val filteredItems = remember(languageItems, searchQuery, showSearch) {
                    if (!showSearch) {
                        languageItems
                    } else {
                        languageItems.filter { (label, code, _) -> matchesOptionSearch(searchQuery, label, code) }
                    }
                }
                OptionsDialog(
                    text = stringResource(R.string.preferred_subtitle_lang),
                    onDismissClick = onDismiss,
                    headerContent = if (showSearch) {
                        {
                            OptionsDialogSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                matchCount = filteredItems.size,
                            )
                        }
                    } else {
                        null
                    },
                ) {
                    if (filteredItems.isEmpty()) {
                        item { OptionsDialogEmptyState(onClearSearch = { searchQuery = "" }) }
                    } else {
                        items(filteredItems) { (label, code, tag) ->
                            RadioTextButton(
                                modifier = Modifier.testTag(tag),
                                text = label,
                                isSelected = preferences.preferredSubtitleLanguage == code,
                                onClick = {
                                    onUpdateLoading(preferences.copy(preferredSubtitleLanguage = code))
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }

            SubtitlePreferenceDialog.TextEncoding -> {
                val autoLabel = stringResource(R.string.subtitle_encoding_auto)
                val encodingItems = remember(autoLabel, supportedCharsets) {
                    listOf(Triple(autoLabel, "", "item_subtitle_encoding_auto")) +
                        supportedCharsets.map { (entry, charset) -> Triple(entry, charset, "item_subtitle_encoding_$charset") }
                }
                val showSearch = shouldShowOptionsSearch(encodingItems.size)
                var searchQuery by rememberSaveable { mutableStateOf("") }
                val filteredItems = remember(encodingItems, searchQuery, showSearch) {
                    if (!showSearch) {
                        encodingItems
                    } else {
                        encodingItems.filter { (label, charset, _) -> matchesOptionSearch(searchQuery, label, charset) }
                    }
                }
                OptionsDialog(
                    text = stringResource(R.string.subtitle_text_encoding),
                    onDismissClick = onDismiss,
                    headerContent = if (showSearch) {
                        {
                            OptionsDialogSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                matchCount = filteredItems.size,
                            )
                        }
                    } else {
                        null
                    },
                ) {
                    if (filteredItems.isEmpty()) {
                        item { OptionsDialogEmptyState(onClearSearch = { searchQuery = "" }) }
                    } else {
                        items(filteredItems) { (label, charset, tag) ->
                            RadioTextButton(
                                modifier = Modifier.testTag(tag),
                                text = label,
                                isSelected = preferences.subtitleTextEncoding == charset,
                                onClick = {
                                    onUpdateLoading(preferences.copy(subtitleTextEncoding = charset))
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }

            SubtitlePreferenceDialog.SearchLanguage -> {
                val allLanguages = OnlineSubtitleLanguageFilter.entries.map { it to it.label() }
                val showSearch = shouldShowOptionsSearch(allLanguages.size)
                var searchQuery by rememberSaveable { mutableStateOf("") }
                val filteredLanguages = if (!showSearch) {
                    allLanguages
                } else {
                    allLanguages.filter { (language, label) ->
                        matchesOptionSearch(searchQuery, label, language.languageCode.orEmpty())
                    }
                }
                OptionsDialog(
                    text = stringResource(R.string.online_subtitle_search_language),
                    onDismissClick = onDismiss,
                    headerContent = if (showSearch) {
                        {
                            OptionsDialogSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                matchCount = filteredLanguages.size,
                            )
                        }
                    } else {
                        null
                    },
                ) {
                    if (filteredLanguages.isEmpty()) {
                        item { OptionsDialogEmptyState(onClearSearch = { searchQuery = "" }) }
                    } else {
                        items(filteredLanguages) { (language, label) ->
                            RadioTextButton(
                                modifier = Modifier.testTag("item_online_subtitle_language_${language.name.lowercase()}"),
                                text = label,
                                isSelected = language == preferences.onlineSubtitleSearchPreferences.languageFilter,
                                onClick = {
                                    onUpdateSearchLanguage(language)
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }

            SubtitlePreferenceDialog.Font -> {
                SubtitleFontPickerDialog(
                    selectedFont = preferences.subtitleFont,
                    fontLibrary = state.fontLibrary,
                    onSelectFont = { font, id ->
                        onSelectFont(font, id)
                        onDismiss()
                    },
                    onRequestRemoveFont = { id ->
                        onShowDialog(SubtitlePreferenceDialog.ConfirmRemoveFont(id))
                    },
                    onDismiss = onDismiss,
                )
            }

            is SubtitlePreferenceDialog.ConfirmRemoveFont -> {
                AppDialog(
                    title = stringResource(R.string.subtitle_remove_font),
                    onDismissRequest = { onShowDialog(SubtitlePreferenceDialog.Font) },
                    content = { MiuixText(stringResource(R.string.subtitle_remove_font_description)) },
                    confirmButton = {
                        MiuixTextButton(
                            modifier = Modifier.testTag("btn_confirm_remove_subtitle_font"),
                            text = stringResource(R.string.remove),
                            onClick = {
                                onRemoveFont(dialog.id)
                                onShowDialog(SubtitlePreferenceDialog.Font)
                            },
                        )
                    },
                    dismissButton = {
                        MiuixTextButton(
                            modifier = Modifier.testTag("btn_cancel_remove_subtitle_font"),
                            text = stringResource(R.string.cancel),
                            onClick = { onShowDialog(SubtitlePreferenceDialog.Font) },
                        )
                    },
                )
            }

            SubtitlePreferenceDialog.ConfirmResetStyle -> {
                AppDialog(
                    title = stringResource(R.string.subtitle_reset_style),
                    onDismissRequest = onDismiss,
                    content = { MiuixText(stringResource(R.string.subtitle_reset_style_description)) },
                    confirmButton = {
                        MiuixTextButton(
                            modifier = Modifier.testTag("btn_confirm_reset_subtitle_style"),
                            text = stringResource(R.string.reset),
                            onClick = {
                                onDismiss()
                                onResetStyle()
                            },
                        )
                    },
                    dismissButton = {
                        MiuixTextButton(
                            modifier = Modifier.testTag("btn_cancel_reset_subtitle_style"),
                            text = stringResource(R.string.cancel),
                            onClick = onDismiss,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SubtitleFontPickerDialog(
    selectedFont: Font,
    fontLibrary: SubtitleFontLibrary,
    onSelectFont: (Font?, String?) -> Unit,
    onRequestRemoveFont: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val removeDescription = stringResource(R.string.subtitle_remove_font)
    val builtInFonts = Font.entries.map { it to it.label() }
    val showSearch = shouldShowOptionsSearch(builtInFonts.size + fontLibrary.fonts.size)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredBuiltIn = if (!showSearch) {
        builtInFonts
    } else {
        builtInFonts.filter { (_, label) -> matchesOptionSearch(searchQuery, label) }
    }
    val filteredCustom = if (!showSearch) {
        fontLibrary.fonts
    } else {
        fontLibrary.fonts.filter { font -> matchesOptionSearch(searchQuery, font.name) }
    }
    OptionsDialog(
        text = stringResource(R.string.subtitle_font),
        onDismissClick = onDismiss,
        headerContent = if (showSearch) {
            {
                OptionsDialogSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    matchCount = filteredBuiltIn.size + filteredCustom.size,
                )
            }
        } else {
            null
        },
    ) {
        if (filteredBuiltIn.isEmpty() && filteredCustom.isEmpty()) {
            item { OptionsDialogEmptyState(onClearSearch = { searchQuery = "" }) }
        } else {
            items(filteredBuiltIn) { (font, label) ->
                RadioTextButton(
                    modifier = Modifier.testTag("item_subtitle_font_${font.name.lowercase()}"),
                    text = label,
                    isSelected = fontLibrary.selectedId == null && selectedFont == font,
                    onClick = { onSelectFont(font, null) },
                )
            }
            items(filteredCustom, key = { it.id }) { font ->
                PresetDeleteOptionRow(
                    modifier = Modifier.testTag("item_subtitle_font_${font.id}"),
                    text = font.name,
                    isSelected = fontLibrary.selectedId == font.id,
                    deleteContentDescription = removeDescription,
                    deleteButtonTestTag = "btn_remove_font_${font.id}",
                    onClick = { onSelectFont(null, font.id) },
                    onDelete = { onRequestRemoveFont(font.id) },
                )
            }
        }
    }
}

@Composable
private fun SubtitleColor.displayLabel(): String = when (this) {
    SubtitleColor.WHITE -> stringResource(R.string.subtitle_color_white)
    SubtitleColor.YELLOW -> stringResource(R.string.subtitle_color_yellow)
    SubtitleColor.CYAN -> stringResource(R.string.subtitle_color_cyan)
    SubtitleColor.GREEN -> stringResource(R.string.subtitle_color_green)
}

@Composable
private fun SubtitleEdgeStyle.displayLabel(): String = when (this) {
    SubtitleEdgeStyle.NONE -> stringResource(R.string.subtitle_edge_none)
    SubtitleEdgeStyle.OUTLINE -> stringResource(R.string.subtitle_edge_outline)
    SubtitleEdgeStyle.DROP_SHADOW -> stringResource(R.string.subtitle_edge_shadow)
    SubtitleEdgeStyle.OUTLINE_AND_DROP_SHADOW -> stringResource(R.string.subtitle_edge_outline_shadow)
}

private fun Float.toDisplayText(): String = String.format(Locale.US, "%.1f", this).removeSuffix(".0")

private fun Float.toSubtitlePositionDisplayText(): String = String.format(Locale.US, "%.1f%%", this * 100)

private fun Float.toSubtitleScaleDisplayText(): String = String.format(Locale.US, "%.0f%%", this * 100)

private fun Float.roundToStep(step: Float): Float {
    val scale = (1f / step).roundToInt().toFloat()
    return (this * scale).roundToInt() / scale
}
