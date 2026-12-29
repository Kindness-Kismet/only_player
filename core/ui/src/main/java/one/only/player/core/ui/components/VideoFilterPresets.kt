package one.only.player.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.VideoFilterBuiltInPreset
import one.only.player.core.model.VideoFilterPreset
import one.only.player.core.model.isVideoFilterPresetSelected
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VideoFilterPresetListContent(
    preferences: PlayerPreferences,
    onApplyBuiltInPreset: (VideoFilterBuiltInPreset) -> Unit,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onDeletePreset: (VideoFilterPreset) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
) {
    val builtInItems = VideoFilterBuiltInPreset.entries.map { it to stringResource(it.labelRes()) }
    val filteredBuiltIn = builtInItems.filter { (_, label) -> matchesOptionSearch(searchQuery, label) }
    val filteredCustom = preferences.videoFilterPresets.filter { preset ->
        matchesOptionSearch(searchQuery, preset.name)
    }
    val hasSearch = searchQuery.isNotBlank()

    // 分组标题置于圆角卡片外侧，与音效均衡器预设保持一致的双卡片与空状态提示。
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (hasSearch && filteredBuiltIn.isEmpty() && filteredCustom.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                OptionsDialogEmptyState()
            }
            return@Column
        }

        if (!hasSearch || filteredBuiltIn.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPresetSectionTitle(
                    text = stringResource(R.string.audio_equalizer_built_in_presets),
                    testTag = "text_video_filter_built_in_presets",
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    filteredBuiltIn.forEach { (preset, label) ->
                        RadioTextButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("option_filter_built_in_${preset.name.lowercase()}"),
                            text = label,
                            isSelected = preferences.isVideoFilterPresetSelected(preset),
                            onClick = { onApplyBuiltInPreset(preset) },
                        )
                    }
                }
            }
        }

        if (!hasSearch || filteredCustom.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPresetSectionTitle(
                    text = stringResource(R.string.audio_equalizer_custom_presets),
                    testTag = "text_video_filter_presets",
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (filteredCustom.isEmpty()) {
                        Text(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("text_video_filter_presets_empty"),
                            text = stringResource(R.string.video_filter_presets_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        val deleteDescription = stringResource(R.string.delete_video_filter_preset)
                        filteredCustom.forEach { preset ->
                            PresetDeleteOptionRow(
                                modifier = Modifier.testTag("option_filter_preset_${preset.id}"),
                                text = preset.name,
                                isSelected = preferences.isVideoFilterPresetSelected(preset),
                                deleteContentDescription = deleteDescription,
                                deleteButtonTestTag = "btn_delete_filter_preset_${preset.id}",
                                onClick = { onApplyPreset(preset) },
                                onDelete = { onDeletePreset(preset) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoFilterPresetPickerDialog(
    preferences: PlayerPreferences,
    onApplyBuiltInPreset: (VideoFilterBuiltInPreset) -> Unit,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onDeletePreset: (VideoFilterPreset) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalCount = VideoFilterBuiltInPreset.entries.size + preferences.videoFilterPresets.size
    val showSearch = shouldShowOptionsSearch(totalCount)
    var searchQuery by rememberSaveable { mutableStateOf("") }

    AppDialog(
        modifier = modifier.testTag("dialog_video_filter_presets"),
        title = stringResource(R.string.video_filter_presets),
        onDismissRequest = onDismissRequest,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showSearch) {
                    OptionsDialogSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = AppDialogDefaults.contentMaxHeight)
                        .verticalScroll(rememberScrollState()),
                ) {
                    VideoFilterPresetListContent(
                        preferences = preferences,
                        onApplyBuiltInPreset = onApplyBuiltInPreset,
                        onApplyPreset = onApplyPreset,
                        onDeletePreset = onDeletePreset,
                        searchQuery = if (showSearch) searchQuery else "",
                    )
                }
            }
        },
        confirmButton = { DoneButton(onClick = onDismissRequest) },
    )
}

@Composable
private fun FilterPresetSectionTitle(
    text: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
fun PlayerPreferences.videoFilterPresetLabel(): String? {
    if (!shouldApplyVideoFilters) return null
    val builtInPreset = VideoFilterBuiltInPreset.entries.firstOrNull { isVideoFilterPresetSelected(it) }
    if (builtInPreset != null) return stringResource(builtInPreset.labelRes())

    return videoFilterPresets.firstOrNull { isVideoFilterPresetSelected(it) }?.name
        ?: stringResource(R.string.audio_equalizer_custom)
}

@StringRes
private fun VideoFilterBuiltInPreset.labelRes(): Int = when (this) {
    VideoFilterBuiltInPreset.ORIGINAL -> R.string.video_filter_preset_original
    VideoFilterBuiltInPreset.CINEMA -> R.string.video_filter_preset_cinema
    VideoFilterBuiltInPreset.VIVID -> R.string.video_filter_preset_vivid
    VideoFilterBuiltInPreset.SOFT -> R.string.video_filter_preset_soft
    VideoFilterBuiltInPreset.NIGHT_VIEW -> R.string.video_filter_preset_night_view
    VideoFilterBuiltInPreset.CLEAR_SHARP -> R.string.video_filter_preset_clear_sharp
    VideoFilterBuiltInPreset.BLACK_AND_WHITE -> R.string.video_filter_preset_black_and_white
    VideoFilterBuiltInPreset.VINTAGE -> R.string.video_filter_preset_vintage
}
