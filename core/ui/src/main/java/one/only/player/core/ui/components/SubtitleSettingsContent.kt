package one.only.player.core.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.nio.charset.Charset
import java.util.Locale
import one.only.player.core.model.Font
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleFontLibrary
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

// 播放与设置共用分类和选择内容，导航由各自入口持有。
enum class SubtitleSettingsPage {
    ROOT,
    MANAGEMENT,
    LOADING,
    LANGUAGE,
    ENCODING,
    DIRECTORY,
    SEARCH,
    SEARCH_LANGUAGE,
    SOURCES,
    SOURCE_ADD,
    STYLE,
    FONTS,
    FONT_LIBRARY,
    COLOR,
    POSITION,
    EDGE,
    POLICY,
}

@Composable
fun SubtitleSettingsPage.title(): String = stringResource(
    when (this) {
        SubtitleSettingsPage.ROOT -> R.string.subtitle
        SubtitleSettingsPage.MANAGEMENT -> R.string.subtitle_management
        SubtitleSettingsPage.LOADING -> R.string.subtitle_loading_settings
        SubtitleSettingsPage.LANGUAGE -> R.string.preferred_subtitle_lang
        SubtitleSettingsPage.ENCODING -> R.string.subtitle_text_encoding
        SubtitleSettingsPage.DIRECTORY -> R.string.subtitle_directory
        SubtitleSettingsPage.SEARCH -> R.string.online_subtitle_search_settings
        SubtitleSettingsPage.SEARCH_LANGUAGE -> R.string.online_subtitle_search_language
        SubtitleSettingsPage.SOURCES -> R.string.online_subtitle_default_sources
        SubtitleSettingsPage.SOURCE_ADD -> R.string.subtitle_add_source
        SubtitleSettingsPage.STYLE -> R.string.subtitle_style
        SubtitleSettingsPage.FONTS -> R.string.subtitle_font
        SubtitleSettingsPage.FONT_LIBRARY -> R.string.subtitle_font_library
        SubtitleSettingsPage.COLOR -> R.string.subtitle_color_background
        SubtitleSettingsPage.POSITION -> R.string.subtitle_position_scale
        SubtitleSettingsPage.EDGE -> R.string.subtitle_edge_style
        SubtitleSettingsPage.POLICY -> R.string.subtitle_style_source
    },
)

@Composable
fun SubtitleFontList(
    preferences: PlayerPreferences,
    library: SubtitleFontLibrary,
    canManage: Boolean,
    isBusy: Boolean,
    onChooseFont: (Font?, String?) -> Unit,
    onImportFonts: () -> Unit,
    onImportDirectory: () -> Unit,
    onRemoveFont: (String) -> Unit,
    onShowLibrary: () -> Unit,
) {
    var pendingRemoval by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Font.entries.forEach { font ->
            SubtitleChoiceRow(
                modifier = Modifier.testTag("item_subtitle_font_${font.name.lowercase()}"),
                title = font.label(),
                isEnabled = !isBusy,
                isSelected = library.selectedId == null && preferences.subtitleFont == font,
                onClick = { onChooseFont(font, null) },
            )
        }
        library.fonts.forEach { font ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubtitleChoiceRow(
                    modifier = Modifier.weight(1f).testTag("item_subtitle_font_${font.id}"),
                    title = font.name,
                    isEnabled = !isBusy,
                    isSelected = library.selectedId == font.id,
                    onClick = { onChooseFont(null, font.id) },
                )
                if (canManage) {
                    MiuixIconButton(
                        modifier = Modifier.testTag("btn_remove_font_${font.id}"),
                        enabled = !isBusy,
                        onClick = { pendingRemoval = font.id },
                    ) {
                        MiuixIcon(AppIcons.Delete, contentDescription = stringResource(R.string.subtitle_remove_font))
                    }
                }
            }
        }
        PreferenceGroup(modifier = Modifier.padding(top = 8.dp)) {
            ClickablePreferenceItem(
                modifier = Modifier.testTag("btn_import_subtitle_fonts"),
                title = stringResource(R.string.external_subtitle_font_import),
                description = stringResource(R.string.subtitle_font_incremental_hint),
                icon = AppIcons.Add,
                isEnabled = !isBusy,
                onClick = onImportFonts,
            )
            ClickablePreferenceItem(
                modifier = Modifier.testTag(if (canManage) "btn_import_subtitle_font_directory" else "btn_subtitle_font_library"),
                title = stringResource(if (canManage) R.string.subtitle_import_font_directory else R.string.subtitle_font_library),
                icon = AppIcons.Folder,
                isEnabled = !isBusy,
                onClick = if (canManage) onImportDirectory else onShowLibrary,
            )
        }
    }
    pendingRemoval?.let { id ->
        AppDialog(
            title = stringResource(R.string.subtitle_remove_font),
            onDismissRequest = { pendingRemoval = null },
            content = { top.yukonga.miuix.kmp.basic.Text(stringResource(R.string.subtitle_remove_font_description)) },
            confirmButton = {
                MiuixTextButton(
                    modifier = Modifier.testTag("btn_confirm_remove_subtitle_font"),
                    text = stringResource(R.string.remove),
                    onClick = {
                        pendingRemoval = null
                        onRemoveFont(id)
                    },
                )
            },
            dismissButton = { MiuixTextButton(modifier = Modifier.testTag("btn_cancel_remove_subtitle_font"), text = stringResource(R.string.cancel), onClick = { pendingRemoval = null }) },
        )
    }
}

@Composable
fun Font.label(): String = stringResource(
    when (this) {
        Font.DEFAULT -> R.string.default_name
        Font.MONOSPACE -> R.string.monospace
        Font.SANS_SERIF -> R.string.sans_serif
        Font.SERIF -> R.string.serif
    },
)

@Composable
fun SubtitleLoadingSettings(
    page: SubtitleSettingsPage,
    preferences: PlayerPreferences,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onNavigate: (SubtitleSettingsPage) -> Unit,
    onSelection: () -> Unit,
) {
    when (page) {
        SubtitleSettingsPage.LANGUAGE -> {
            val locales = remember {
                Locale.getAvailableLocales().filter { it.language.isNotBlank() }.distinctBy { it.language }.sortedBy { it.displayLanguage }
            }
            SubtitleChoiceRow(
                modifier = Modifier.testTag("item_subtitle_language_none"),
                title = stringResource(R.string.none),
                isSelected = preferences.preferredSubtitleLanguage.isBlank(),
                onClick = {
                    onPreferencesChange(preferences.copy(preferredSubtitleLanguage = ""))
                    onSelection()
                },
            )
            locales.forEach { locale ->
                SubtitleChoiceRow(
                    modifier = Modifier.testTag("item_subtitle_language_${locale.language}"),
                    title = locale.displayLanguage,
                    isSelected = preferences.preferredSubtitleLanguage == locale.language,
                    onClick = {
                        onPreferencesChange(preferences.copy(preferredSubtitleLanguage = locale.language))
                        onSelection()
                    },
                )
            }
        }
        SubtitleSettingsPage.ENCODING -> {
            SubtitleChoiceRow(
                modifier = Modifier.testTag("item_subtitle_encoding_auto"),
                title = stringResource(R.string.subtitle_encoding_auto),
                isSelected = preferences.subtitleTextEncoding.isBlank(),
                onClick = {
                    onPreferencesChange(preferences.copy(subtitleTextEncoding = ""))
                    onSelection()
                },
            )
            stringArrayResource(R.array.charsets_list).forEach { entry ->
                val charset = entry.substringAfterLast('(', "").removeSuffix(")")
                if (charset.isBlank() || !Charset.isSupported(charset)) return@forEach
                SubtitleChoiceRow(
                    modifier = Modifier.testTag("item_subtitle_encoding_$charset"),
                    title = entry,
                    isSelected = preferences.subtitleTextEncoding == charset,
                    onClick = {
                        onPreferencesChange(preferences.copy(subtitleTextEncoding = charset))
                        onSelection()
                    },
                )
            }
        }
        else -> PreferenceGroup {
            PreferenceSwitch(
                modifier = Modifier.testTag("switch_settings_subtitle_auto_load"),
                title = stringResource(R.string.subtitle_auto_load),
                icon = AppIcons.Magic,
                isChecked = preferences.isSubtitleAutoLoadEnabled,
                onClick = { onPreferencesChange(preferences.copy(isSubtitleAutoLoadEnabled = !preferences.isSubtitleAutoLoadEnabled)) },
            )
            ClickablePreferenceItem(
                modifier = Modifier.testTag("item_settings_subtitle_language"),
                title = stringResource(R.string.preferred_subtitle_lang),
                description = preferences.preferredSubtitleLanguage.takeIf(String::isNotBlank)?.let { Locale.forLanguageTag(it).displayLanguage }
                    ?: stringResource(R.string.none),
                icon = AppIcons.Language,
                isEnabled = preferences.isSubtitleAutoLoadEnabled,
                onClick = { onNavigate(SubtitleSettingsPage.LANGUAGE) },
            )
            PreferenceSwitch(
                modifier = Modifier.testTag("switch_settings_subtitle_remember_track"),
                title = stringResource(R.string.remember_subtitle_track),
                icon = AppIcons.Bookmark,
                isChecked = preferences.shouldRememberSubtitleTrack,
                onClick = { onPreferencesChange(preferences.copy(shouldRememberSubtitleTrack = !preferences.shouldRememberSubtitleTrack)) },
            )
            ClickablePreferenceItem(
                modifier = Modifier.testTag("item_settings_subtitle_encoding"),
                title = stringResource(R.string.subtitle_text_encoding),
                description = preferences.subtitleTextEncoding.ifBlank { stringResource(R.string.subtitle_encoding_auto) },
                icon = AppIcons.Code,
                onClick = { onNavigate(SubtitleSettingsPage.ENCODING) },
            )
        }
    }
}

@Composable
fun SubtitleStylePolicy(
    preferences: PlayerPreferences,
    onPreferencesChange: (PlayerPreferences) -> Unit,
) {
    val context = LocalContext.current
    PreferenceGroup {
        PreferenceSwitchWithDivider(
            modifier = Modifier.testTag("item_settings_subtitle_system_caption_style"),
            switchModifier = Modifier.testTag("switch_settings_subtitle_system_caption_style"),
            title = stringResource(R.string.system_caption_style),
            description = stringResource(R.string.system_caption_style_desc),
            icon = AppIcons.Caption,
            isChecked = preferences.shouldUseSystemCaptionStyle,
            onChecked = { onPreferencesChange(preferences.copy(shouldUseSystemCaptionStyle = !preferences.shouldUseSystemCaptionStyle)) },
            onClick = { context.startActivity(Intent(Settings.ACTION_CAPTIONING_SETTINGS)) },
        )
        PreferenceSwitch(
            modifier = Modifier.testTag("switch_settings_subtitle_embedded_styles"),
            title = stringResource(R.string.embedded_styles),
            description = stringResource(R.string.embedded_styles_desc),
            icon = AppIcons.Brush,
            isChecked = preferences.shouldApplyEmbeddedStyles,
            isEnabled = !preferences.shouldUseSystemCaptionStyle,
            onClick = { onPreferencesChange(preferences.copy(shouldApplyEmbeddedStyles = !preferences.shouldApplyEmbeddedStyles)) },
        )
    }
}
