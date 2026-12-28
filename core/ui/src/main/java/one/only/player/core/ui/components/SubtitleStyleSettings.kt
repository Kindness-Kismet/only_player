package one.only.player.core.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.SubtitleFontLibrary
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

@Composable
fun SubtitleStyleSettings(
    page: SubtitleSettingsPage,
    preferences: PlayerPreferences,
    fontLibrary: SubtitleFontLibrary,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onNavigate: (SubtitleSettingsPage) -> Unit,
    onResetStyle: () -> Unit,
    isBitmapSubtitle: Boolean = false,
) {
    if (isBitmapSubtitle) {
        MiuixText(stringResource(R.string.subtitle_bitmap_style_description))
        SubtitleStylePanel(preferences, onPreferencesChange, SubtitleStyleSection.BITMAP)
        return
    }
    when (page) {
        SubtitleSettingsPage.POLICY -> SubtitleStylePolicy(preferences, onPreferencesChange)
        SubtitleSettingsPage.COLOR -> SubtitleStylePanel(preferences, onPreferencesChange, SubtitleStyleSection.COLOR)
        SubtitleSettingsPage.POSITION -> SubtitleStylePanel(preferences, onPreferencesChange, SubtitleStyleSection.POSITION)
        SubtitleSettingsPage.EDGE -> SubtitleStylePanel(preferences, onPreferencesChange, SubtitleStyleSection.EDGE)
        else -> SubtitleStyleOverview(preferences, fontLibrary, onPreferencesChange, onNavigate, onResetStyle)
    }
}

@Composable
private fun SubtitleStyleOverview(
    preferences: PlayerPreferences,
    library: SubtitleFontLibrary,
    onPreferencesChange: (PlayerPreferences) -> Unit,
    onNavigate: (SubtitleSettingsPage) -> Unit,
    onResetStyle: () -> Unit,
) {
    val context = LocalContext.current
    var shouldConfirmReset by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(SettingsGroupGap)) {
        if (preferences.shouldUseSystemCaptionStyle) {
            PreferenceGroup {
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_style_policy"),
                    title = stringResource(R.string.subtitle_style_source),
                    description = stringResource(R.string.system_caption_style),
                    icon = AppIcons.Caption,
                    onClick = { onNavigate(SubtitleSettingsPage.POLICY) },
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_open_system_caption_settings"),
                    title = stringResource(R.string.subtitle_open_system_style),
                    icon = AppIcons.Settings,
                    onClick = { context.startActivity(Intent(Settings.ACTION_CAPTIONING_SETTINGS)) },
                )
            }
        } else {
            PreferenceGroup {
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_fonts"),
                    title = stringResource(R.string.subtitle_font),
                    description = library.selectedFont?.name ?: preferences.subtitleFont.label(),
                    icon = AppIcons.Font,
                    onClick = { onNavigate(SubtitleSettingsPage.FONTS) },
                )
            }
            SubtitleStylePanel(preferences, onPreferencesChange, SubtitleStyleSection.TEXT)
            PreferenceGroup {
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_colors"),
                    title = stringResource(R.string.subtitle_color_background),
                    icon = AppIcons.PaintBucket,
                    onClick = { onNavigate(SubtitleSettingsPage.COLOR) },
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_position"),
                    title = stringResource(R.string.subtitle_position_scale),
                    icon = AppIcons.Length,
                    onClick = { onNavigate(SubtitleSettingsPage.POSITION) },
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_edges"),
                    title = stringResource(R.string.subtitle_edge_style),
                    icon = AppIcons.BorderOuter,
                    onClick = { onNavigate(SubtitleSettingsPage.EDGE) },
                )
                ClickablePreferenceItem(
                    modifier = Modifier.testTag("btn_subtitle_style_policy"),
                    title = stringResource(R.string.subtitle_style_source),
                    description = stringResource(if (preferences.shouldApplyEmbeddedStyles) R.string.embedded_styles else R.string.subtitle_custom_style),
                    icon = AppIcons.Brush,
                    onClick = { onNavigate(SubtitleSettingsPage.POLICY) },
                )
            }
        }
        ClickablePreferenceItem(
            modifier = Modifier.testTag("btn_reset_subtitle_style"),
            title = stringResource(R.string.subtitle_reset_style),
            icon = AppIcons.History,
            onClick = { shouldConfirmReset = true },
        )
    }
    if (shouldConfirmReset) {
        AppDialog(
            title = stringResource(R.string.subtitle_reset_style),
            onDismissRequest = { shouldConfirmReset = false },
            content = { MiuixText(stringResource(R.string.subtitle_reset_style_description)) },
            confirmButton = {
                MiuixTextButton(
                    modifier = Modifier.testTag("btn_confirm_reset_subtitle_style"),
                    text = stringResource(R.string.reset),
                    onClick = {
                        shouldConfirmReset = false
                        onResetStyle()
                    },
                )
            },
            dismissButton = { MiuixTextButton(modifier = Modifier.testTag("btn_cancel_reset_subtitle_style"), text = stringResource(R.string.cancel), onClick = { shouldConfirmReset = false }) },
        )
    }
}
