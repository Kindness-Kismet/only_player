package one.only.player.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.CustomSubtitleSource
import one.only.player.core.model.OnlineSubtitleLanguageFilter
import one.only.player.core.model.OnlineSubtitleProvider
import one.only.player.core.model.OnlineSubtitleSearchPreferences
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.label

@Composable
fun SubtitleSearchSettings(
    page: SubtitleSettingsPage,
    preferences: OnlineSubtitleSearchPreferences,
    onNavigate: (SubtitleSettingsPage) -> Unit,
    onLanguageChange: (OnlineSubtitleLanguageFilter) -> Unit,
    onProviderToggle: (OnlineSubtitleProvider) -> Unit,
    onCustomSourcesChange: (List<CustomSubtitleSource>) -> Unit,
    onSourceAdded: () -> Unit,
) {
    when (page) {
        SubtitleSettingsPage.SEARCH_LANGUAGE -> OnlineSubtitleLanguageFilter.entries.forEach { language ->
            SubtitleChoiceRow(
                modifier = Modifier.testTag("item_online_subtitle_language_${language.name.lowercase()}"),
                title = language.label(),
                isSelected = language == preferences.languageFilter,
                onClick = { onLanguageChange(language) },
            )
        }
        SubtitleSettingsPage.SOURCE_ADD -> CustomSubtitleSourceForm { source ->
            onCustomSourcesChange(preferences.customSources + source)
            onSourceAdded()
        }
        SubtitleSettingsPage.SOURCES -> {
            PreferenceGroup {
                OnlineSubtitleProvider.entries.filter { it != OnlineSubtitleProvider.CUSTOM }.forEach { provider ->
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_online_subtitle_provider_${provider.name.lowercase()}"),
                        title = provider.label(),
                        icon = AppIcons.Server,
                        isChecked = provider in preferences.providers,
                        onClick = { onProviderToggle(provider) },
                    )
                }
                preferences.customSources.forEach { source ->
                    PreferenceSwitch(
                        modifier = Modifier.testTag("switch_subtitle_source_${source.id}"),
                        title = source.name,
                        icon = AppIcons.Server,
                        isChecked = source.isEnabled,
                        onClick = { onCustomSourcesChange(preferences.customSources.map { if (it.id == source.id) it.copy(isEnabled = !it.isEnabled) else it }) },
                    )
                    ClickablePreferenceItem(
                        modifier = Modifier.testTag("btn_remove_subtitle_source_${source.id}"),
                        title = stringResource(R.string.subtitle_remove_source),
                        description = source.name,
                        icon = AppIcons.Delete,
                        onClick = { onCustomSourcesChange(preferences.customSources.filterNot { it.id == source.id }) },
                    )
                }
            }
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_add_subtitle_source"),
                title = stringResource(R.string.subtitle_add_source),
                icon = AppIcons.Add,
                onClick = { onNavigate(SubtitleSettingsPage.SOURCE_ADD) },
            )
        }
        else -> PreferenceGroup {
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_online_subtitle_language"),
                title = stringResource(R.string.online_subtitle_search_language),
                description = preferences.languageFilter.label(),
                icon = AppIcons.Translate,
                onClick = { onNavigate(SubtitleSettingsPage.SEARCH_LANGUAGE) },
            )
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_online_subtitle_sources"),
                title = stringResource(R.string.online_subtitle_default_sources),
                icon = AppIcons.Server,
                onClick = { onNavigate(SubtitleSettingsPage.SOURCES) },
            )
        }
    }
}
