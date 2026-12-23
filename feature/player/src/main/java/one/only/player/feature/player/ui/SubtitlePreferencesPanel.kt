package one.only.player.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import one.only.player.core.data.repository.ExternalSubtitleFontSource
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleFontLibrary
import one.only.player.core.ui.components.AppVerticalScrollbar
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.components.SubtitleDirectorySettings
import one.only.player.core.ui.components.SubtitleFontList
import one.only.player.core.ui.components.SubtitleLoadingSettings
import one.only.player.core.ui.components.SubtitleSamplePreview
import one.only.player.core.ui.components.SubtitleSearchSettings
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.SubtitleStyleSettings
import one.only.player.feature.player.PlayerViewModel
import one.only.player.feature.player.SubtitlePanelState
import one.only.player.feature.player.SubtitlePanelViewModel
import one.only.player.feature.player.state.TracksState
import one.only.player.feature.player.state.rememberCuesState

val SubtitleSettingsPage.isStylePage: Boolean
    get() = this in setOf(
        SubtitleSettingsPage.STYLE,
        SubtitleSettingsPage.FONTS,
        SubtitleSettingsPage.FONT_LIBRARY,
        SubtitleSettingsPage.COLOR,
        SubtitleSettingsPage.POSITION,
        SubtitleSettingsPage.EDGE,
        SubtitleSettingsPage.POLICY,
    )

@Composable
internal fun SubtitlePreferencesPanel(
    page: SubtitleSettingsPage,
    player: Player,
    tracks: TracksState,
    preferences: PlayerPreferences,
    fonts: SubtitleFontLibrary,
    fontSource: ExternalSubtitleFontSource?,
    state: SubtitlePanelState,
    panelViewModel: SubtitlePanelViewModel,
    playerViewModel: PlayerViewModel,
    onStyleChange: (PlayerPreferences) -> Unit,
    onNavigate: (SubtitleSettingsPage) -> Unit,
    onBack: () -> Unit,
    onImportFonts: () -> Unit,
    onImportFontDirectory: () -> Unit,
    onSelectDirectory: () -> Unit,
) {
    val cues = rememberCuesState(player).cues
    val selected = tracks.tracks.firstOrNull { it.isSelected }
    var isBitmapSubtitle by remember(tracks.mediaId, selected?.mediaTrackGroup?.id) { mutableStateOf(false) }
    LaunchedEffect(cues) {
        if (cues.isNotEmpty()) isBitmapSubtitle = cues.any { it.bitmap != null }
    }
    LaunchedEffect(page) {
        if (page == SubtitleSettingsPage.DIRECTORY) panelViewModel.refreshDirectory()
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val hasPreviewSpace = maxHeight > 230.dp
        val scrollState = rememberScrollState()
        Column(modifier = Modifier.fillMaxSize().testTag("panel_subtitle_${page.name.lowercase()}")) {
            if (page.isStylePage && !isBitmapSubtitle && hasPreviewSpace) {
                SubtitleSamplePreview(preferences, fontSource?.typeface, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
                ) {
                    when (page) {
                        SubtitleSettingsPage.FONTS, SubtitleSettingsPage.FONT_LIBRARY -> SubtitleFontList(
                            preferences = preferences,
                            library = fonts,
                            canManage = page == SubtitleSettingsPage.FONT_LIBRARY,
                            isBusy = state.isBusy,
                            onChooseFont = panelViewModel::selectFont,
                            onImportFonts = onImportFonts,
                            onImportDirectory = onImportFontDirectory,
                            onRemoveFont = panelViewModel::removeFont,
                            onShowLibrary = { onNavigate(SubtitleSettingsPage.FONT_LIBRARY) },
                        )
                        SubtitleSettingsPage.DIRECTORY -> SubtitleDirectorySettings(preferences, state.directoryStatus, panelViewModel::updateLoading, onSelectDirectory)
                        SubtitleSettingsPage.LOADING, SubtitleSettingsPage.LANGUAGE, SubtitleSettingsPage.ENCODING -> SubtitleLoadingSettings(page, preferences, panelViewModel::updateLoading, onNavigate, onBack)
                        SubtitleSettingsPage.SEARCH, SubtitleSettingsPage.SEARCH_LANGUAGE, SubtitleSettingsPage.SOURCES, SubtitleSettingsPage.SOURCE_ADD -> SubtitleSearchSettings(
                            page = page,
                            preferences = preferences.onlineSubtitleSearchPreferences,
                            onNavigate = onNavigate,
                            onLanguageChange = {
                                playerViewModel.onOnlineSubtitleLanguageFilterChange(it)
                                onBack()
                            },
                            onProviderToggle = playerViewModel::onOnlineSubtitleProviderToggle,
                            onCustomSourcesChange = panelViewModel::updateCustomSources,
                            onSourceAdded = onBack,
                        )
                        else -> SubtitleStyleSettings(page, preferences, fonts, onStyleChange, onNavigate, panelViewModel::resetStyle, isBitmapSubtitle)
                    }
                }
                AppVerticalScrollbar(
                    state = scrollState,
                    contentPadding = PaddingValues(bottom = 24.dp),
                )
            }
        }
    }
}
