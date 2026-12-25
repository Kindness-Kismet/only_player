package one.only.player.settings.screens.subtitle

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.only.player.core.common.extensions.toDocumentTreeRootUri
import one.only.player.core.ui.R
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppScaffold
import one.only.player.core.ui.components.AppTopAppBar
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.ClickablePreferenceItem
import one.only.player.core.ui.components.PreferenceGroup
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.SubtitleDirectorySettings
import one.only.player.core.ui.components.SubtitleFontList
import one.only.player.core.ui.components.SubtitleLoadingSettings
import one.only.player.core.ui.components.SubtitleSamplePreview
import one.only.player.core.ui.components.SubtitleSearchSettings
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.SubtitleStyleSettings
import one.only.player.core.ui.components.title
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.withBottomFallback
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon

@Composable
fun SubtitlePreferencesScreen(
    onNavigateUp: () -> Unit,
    viewModel: SubtitlePreferencesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var routes by remember { mutableStateOf(listOf(SubtitleSettingsPage.ROOT)) }
    val page = routes.last()
    val context = LocalContext.current
    val holder = rememberSaveableStateHolder()
    val fontPicker = rememberLauncherForActivityResult(OpenMultipleDocuments(), viewModel::importFonts)
    val fontDirectoryPicker = rememberLauncherForActivityResult(OpenDocumentTree(), viewModel::importFontDirectory)
    val subtitleDirectoryPicker = rememberLauncherForActivityResult(OpenDocumentTree(), viewModel::selectDirectory)
    fun back() {
        if (routes.size > 1) {
            holder.removeState(page.name)
            routes = routes.dropLast(1)
        } else {
            onNavigateUp()
        }
    }
    fun navigate(target: SubtitleSettingsPage) {
        routes = routes + target
    }
    BackHandler(enabled = routes.size > 1) { back() }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(page) {
        if (page == SubtitleSettingsPage.DIRECTORY) viewModel.refreshDirectory()
    }
    val scrollState = rememberScrollState()
    AppScaffold(
        topBar = {
            AppTopAppBar(
                title = page.title(),
                navigationIcon = {
                    AppIconButton(onClick = ::back, modifier = Modifier.padding(start = 12.dp).testTag("button_subtitle_back")) {
                        MiuixIcon(AppIcons.ArrowBack, contentDescription = stringResource(R.string.navigate_up))
                    }
                },
            )
        },
    ) { padding ->
        val contentPadding = padding.withBottomFallback()
        holder.SaveableStateProvider(page.name) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .verticalScroll(state = scrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
                ) {
                    when (page) {
                        SubtitleSettingsPage.ROOT -> PreferenceGroup {
                            ClickablePreferenceItem(
                                modifier = Modifier.testTag("item_settings_subtitle_management"),
                                title = stringResource(R.string.subtitle_management),
                                icon = AppIcons.Subtitle,
                                onClick = { navigate(SubtitleSettingsPage.MANAGEMENT) },
                            )
                            ClickablePreferenceItem(
                                modifier = Modifier.testTag("item_settings_subtitle_style"),
                                title = stringResource(R.string.subtitle_style),
                                icon = AppIcons.FontSize,
                                onClick = { navigate(SubtitleSettingsPage.STYLE) },
                            )
                        }
                        SubtitleSettingsPage.MANAGEMENT -> PreferenceGroup {
                            listOf(SubtitleSettingsPage.DIRECTORY, SubtitleSettingsPage.LOADING, SubtitleSettingsPage.SEARCH).forEach { target ->
                                ClickablePreferenceItem(
                                    modifier = Modifier.testTag("item_subtitle_settings_${target.name.lowercase()}"),
                                    title = target.title(),
                                    icon = when (target) {
                                        SubtitleSettingsPage.DIRECTORY -> AppIcons.Folder
                                        SubtitleSettingsPage.LOADING -> AppIcons.SubtitleLoad
                                        else -> AppIcons.GlobalSearch
                                    },
                                    onClick = { navigate(target) },
                                )
                            }
                        }
                        SubtitleSettingsPage.LOADING, SubtitleSettingsPage.LANGUAGE, SubtitleSettingsPage.ENCODING -> SubtitleLoadingSettings(
                            page,
                            state.preferences,
                            viewModel::updateLoading,
                            ::navigate,
                            ::back,
                        )
                        SubtitleSettingsPage.DIRECTORY -> SubtitleDirectorySettings(
                            preferences = state.preferences,
                            status = state.directoryStatus,
                            onPreferencesChange = viewModel::updateLoading,
                            onChooseDirectory = { subtitleDirectoryPicker.launch(state.preferences.subtitleDirectory.uri?.toUri()?.toDocumentTreeRootUri()) },
                        )
                        SubtitleSettingsPage.SEARCH, SubtitleSettingsPage.SEARCH_LANGUAGE, SubtitleSettingsPage.SOURCES, SubtitleSettingsPage.SOURCE_ADD -> SubtitleSearchSettings(
                            page = page,
                            preferences = state.preferences.onlineSubtitleSearchPreferences,
                            onNavigate = ::navigate,
                            onLanguageChange = {
                                viewModel.updateSearchLanguage(it)
                                back()
                            },
                            onProviderToggle = viewModel::toggleProvider,
                            onCustomSourcesChange = viewModel::updateCustomSources,
                            onSourceAdded = ::back,
                        )
                        SubtitleSettingsPage.FONTS, SubtitleSettingsPage.FONT_LIBRARY -> {
                            SubtitleSamplePreview(state.preferences, state.typeface)
                            SubtitleFontList(
                                preferences = state.preferences,
                                library = state.fontLibrary,
                                canManage = page == SubtitleSettingsPage.FONT_LIBRARY,
                                isBusy = state.isBusy,
                                onChooseFont = viewModel::selectFont,
                                onImportFonts = { fontPicker.launch(arrayOf("*/*")) },
                                onImportDirectory = { fontDirectoryPicker.launch(null) },
                                onRemoveFont = viewModel::removeFont,
                                onShowLibrary = { navigate(SubtitleSettingsPage.FONT_LIBRARY) },
                            )
                        }
                        else -> {
                            SubtitleSamplePreview(state.preferences, state.typeface)
                            SubtitleStyleSettings(page, state.preferences, state.fontLibrary, viewModel::updateStyle, ::navigate, viewModel::resetStyle)
                        }
                    }
                }
                AppVerticalScrollbar(
                    state = scrollState,
                    contentPadding = contentPadding,
                )
            }
        }
    }
}
