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
import one.only.player.core.model.AudioEqualizerBuiltInPreset
import one.only.player.core.model.AudioEqualizerPreset
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.isAudioEqualizerPresetSelected
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AudioEqualizerPresetListContent(
    preferences: PlayerPreferences,
    onApplyBuiltInPreset: (AudioEqualizerBuiltInPreset) -> Unit,
    onApplyPreset: (AudioEqualizerPreset) -> Unit,
    onDeletePreset: (AudioEqualizerPreset) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    isEmbeddedInCard: Boolean = false,
    onClearSearch: (() -> Unit)? = null,
) {
    val builtInItems = AudioEqualizerBuiltInPreset.entries.map { it to stringResource(it.labelRes()) }
    val filteredBuiltIn = builtInItems.filter { (_, label) -> matchesOptionSearch(searchQuery, label) }
    val filteredCustom = preferences.audioEqualizerPresets.filter { preset ->
        matchesOptionSearch(searchQuery, preset.name)
    }
    val hasSearch = searchQuery.isNotBlank()

    // 弹窗内嵌态共用外层卡片以消除套娃；独立面板仍保留分组标题与双卡片结构。
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(if (isEmbeddedInCard) 0.dp else 12.dp),
    ) {
        if (hasSearch && filteredBuiltIn.isEmpty() && filteredCustom.isEmpty()) {
            if (isEmbeddedInCard) {
                OptionsDialogEmptyState(onClearSearch = onClearSearch)
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    OptionsDialogEmptyState(onClearSearch = onClearSearch)
                }
            }
            return@Column
        }

        val showBuiltIn = !hasSearch || filteredBuiltIn.isNotEmpty()
        val showCustom = !hasSearch || filteredCustom.isNotEmpty()

        if (isEmbeddedInCard) {
            if (showBuiltIn) {
                PresetSectionTitle(
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                    text = stringResource(R.string.audio_equalizer_built_in_presets),
                    testTag = "text_audio_equalizer_built_in_presets",
                )
                filteredBuiltIn.forEach { (preset, label) ->
                    RadioTextButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("option_equalizer_built_in_${preset.name.lowercase()}"),
                        text = label,
                        isSelected = preferences.isAudioEqualizerPresetSelected(preset),
                        onClick = { onApplyBuiltInPreset(preset) },
                    )
                }
            }
            if (showBuiltIn && showCustom) {
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
            }
            if (showCustom) {
                PresetSectionTitle(
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                    text = stringResource(R.string.audio_equalizer_custom_presets),
                    testTag = "text_audio_equalizer_presets",
                )
                if (filteredCustom.isEmpty()) {
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("text_audio_equalizer_presets_empty"),
                        text = stringResource(R.string.audio_equalizer_presets_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    val deleteDescription = stringResource(R.string.delete_audio_equalizer_preset)
                    filteredCustom.forEach { preset ->
                        PresetDeleteOptionRow(
                            modifier = Modifier.testTag("option_equalizer_preset_${preset.id}"),
                            text = preset.name,
                            isSelected = preferences.isAudioEqualizerPresetSelected(preset),
                            deleteContentDescription = deleteDescription,
                            deleteButtonTestTag = "btn_delete_equalizer_preset_${preset.id}",
                            onClick = { onApplyPreset(preset) },
                            onDelete = { onDeletePreset(preset) },
                        )
                    }
                }
            }
            return@Column
        }

        if (showBuiltIn) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PresetSectionTitle(
                    text = stringResource(R.string.audio_equalizer_built_in_presets),
                    testTag = "text_audio_equalizer_built_in_presets",
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    filteredBuiltIn.forEach { (preset, label) ->
                        RadioTextButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("option_equalizer_built_in_${preset.name.lowercase()}"),
                            text = label,
                            isSelected = preferences.isAudioEqualizerPresetSelected(preset),
                            onClick = { onApplyBuiltInPreset(preset) },
                        )
                    }
                }
            }
        }

        if (showCustom) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PresetSectionTitle(
                    text = stringResource(R.string.audio_equalizer_custom_presets),
                    testTag = "text_audio_equalizer_presets",
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (filteredCustom.isEmpty()) {
                        Text(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("text_audio_equalizer_presets_empty"),
                            text = stringResource(R.string.audio_equalizer_presets_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        val deleteDescription = stringResource(R.string.delete_audio_equalizer_preset)
                        filteredCustom.forEach { preset ->
                            PresetDeleteOptionRow(
                                modifier = Modifier.testTag("option_equalizer_preset_${preset.id}"),
                                text = preset.name,
                                isSelected = preferences.isAudioEqualizerPresetSelected(preset),
                                deleteContentDescription = deleteDescription,
                                deleteButtonTestTag = "btn_delete_equalizer_preset_${preset.id}",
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
fun AudioEqualizerPresetPickerDialog(
    preferences: PlayerPreferences,
    onApplyBuiltInPreset: (AudioEqualizerBuiltInPreset) -> Unit,
    onApplyPreset: (AudioEqualizerPreset) -> Unit,
    onDeletePreset: (AudioEqualizerPreset) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalCount = AudioEqualizerBuiltInPreset.entries.size + preferences.audioEqualizerPresets.size
    val showSearch = shouldShowOptionsSearch(totalCount)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val builtInLabels = AudioEqualizerBuiltInPreset.entries.map { stringResource(it.labelRes()) }
    val matchCount = if (showSearch && searchQuery.isNotBlank()) {
        builtInLabels.count { matchesOptionSearch(searchQuery, it) } +
            preferences.audioEqualizerPresets.count { matchesOptionSearch(searchQuery, it.name) }
    } else {
        null
    }

    AppDialog(
        modifier = modifier.testTag("dialog_audio_equalizer_presets"),
        title = stringResource(R.string.audio_equalizer_presets),
        onDismissRequest = onDismissRequest,
        content = {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showSearch) {
                        OptionsDialogSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            matchCount = matchCount,
                        )
                        HorizontalDivider()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = AppDialogDefaults.contentMaxHeight)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        AudioEqualizerPresetListContent(
                            preferences = preferences,
                            onApplyBuiltInPreset = onApplyBuiltInPreset,
                            onApplyPreset = onApplyPreset,
                            onDeletePreset = onDeletePreset,
                            searchQuery = if (showSearch) searchQuery else "",
                            isEmbeddedInCard = true,
                            onClearSearch = if (showSearch && searchQuery.isNotEmpty()) {
                                { searchQuery = "" }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { DoneButton(onClick = onDismissRequest) },
    )
}

@Composable
private fun PresetSectionTitle(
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
internal fun PlayerPreferences.audioEqualizerPresetLabel(): String {
    val levels = audioEqualizerBandLevels
    val builtInPreset = AudioEqualizerBuiltInPreset.entries.firstOrNull { it.bandLevels == levels }
    if (builtInPreset != null) return stringResource(builtInPreset.labelRes())

    return audioEqualizerPresets.firstOrNull { it.bandLevels == levels }?.name
        ?: stringResource(R.string.audio_equalizer_custom)
}

@StringRes
private fun AudioEqualizerBuiltInPreset.labelRes(): Int = when (this) {
    AudioEqualizerBuiltInPreset.FLAT -> R.string.equalizer_preset_flat
    AudioEqualizerBuiltInPreset.VOCAL -> R.string.equalizer_preset_vocal
    AudioEqualizerBuiltInPreset.BASS_BOOST -> R.string.equalizer_preset_bass_boost
    AudioEqualizerBuiltInPreset.TREBLE_BOOST -> R.string.equalizer_preset_treble_boost
    AudioEqualizerBuiltInPreset.CINEMA -> R.string.equalizer_preset_cinema
    AudioEqualizerBuiltInPreset.NIGHT -> R.string.equalizer_preset_night
    AudioEqualizerBuiltInPreset.POP -> R.string.equalizer_preset_pop
    AudioEqualizerBuiltInPreset.ROCK -> R.string.equalizer_preset_rock
    AudioEqualizerBuiltInPreset.JAZZ -> R.string.equalizer_preset_jazz
    AudioEqualizerBuiltInPreset.CLASSICAL -> R.string.equalizer_preset_classical
    AudioEqualizerBuiltInPreset.ELECTRONIC -> R.string.equalizer_preset_electronic
    AudioEqualizerBuiltInPreset.ACOUSTIC -> R.string.equalizer_preset_acoustic
}
