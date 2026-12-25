package one.only.player.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.VideoFilterPreset
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Card

@Composable
fun VideoFilterPresetListContent(
    preferences: PlayerPreferences,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onDeletePreset: (VideoFilterPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (preferences.videoFilterPresets.isEmpty()) return

    val deleteDescription = stringResource(R.string.delete_video_filter_preset)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        preferences.videoFilterPresets.forEach { preset ->
            PresetDeleteOptionRow(
                modifier = Modifier.testTag("option_filter_preset_${preset.id}"),
                text = preset.name,
                isSelected = preferences.matchesVideoFilterPreset(preset),
                deleteContentDescription = deleteDescription,
                deleteButtonTestTag = "btn_delete_filter_preset_${preset.id}",
                onClick = { onApplyPreset(preset) },
                onDelete = { onDeletePreset(preset) },
            )
        }
    }
}

@Composable
fun VideoFilterPresetPickerDialog(
    preferences: PlayerPreferences,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onDeletePreset: (VideoFilterPreset) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 删除最后一个滤镜预设后自动关闭弹窗，避免滞留在空白对话框中。
    LaunchedEffect(preferences.videoFilterPresets.isEmpty()) {
        if (preferences.videoFilterPresets.isEmpty()) {
            onDismissRequest()
        }
    }

    AppDialog(
        modifier = modifier.testTag("dialog_video_filter_presets"),
        title = stringResource(R.string.video_filter_presets),
        onDismissRequest = onDismissRequest,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = AppDialogDefaults.contentMaxHeight)
                    .verticalScroll(rememberScrollState()),
            ) {
                VideoFilterPresetListContent(
                    preferences = preferences,
                    onApplyPreset = onApplyPreset,
                    onDeletePreset = onDeletePreset,
                )
            }
        },
        confirmButton = { DoneButton(onClick = onDismissRequest) },
    )
}

private fun PlayerPreferences.matchesVideoFilterPreset(preset: VideoFilterPreset): Boolean = videoBrightness == preset.brightness &&
    videoContrast == preset.contrast &&
    videoSaturation == preset.saturation &&
    videoHue == preset.hue &&
    videoGamma == preset.gamma &&
    videoSharpening == preset.sharpening
