package one.only.player.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.extensions.ExternalAudioTrack
import one.only.player.feature.player.extensions.externalAudioTrackId
import one.only.player.feature.player.extensions.getName
import one.only.player.feature.player.state.rememberTracksState
import one.only.player.feature.player.ui.panel.PanelActionButton
import one.only.player.feature.player.ui.panel.PanelOptionList
import one.only.player.feature.player.ui.panel.PanelOptionRow
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.AudioTrackSelectorView(
    modifier: Modifier = Modifier,
    shouldShow: Boolean,
    player: Player,
    onSelectAudioTrackClick: () -> Unit = {},
    onRemoveAudioTrackClick: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    OverlayView(
        modifier = modifier,
        shouldShow = shouldShow,
        title = stringResource(R.string.select_audio_track),
    ) {
        AudioTrackSelectorContent(
            player = player,
            onSelectAudioTrackClick = onSelectAudioTrackClick,
            onRemoveAudioTrackClick = onRemoveAudioTrackClick,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AudioTrackSelectorContent(
    player: Player,
    onSelectAudioTrackClick: () -> Unit = {},
    onRemoveAudioTrackClick: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val audioTracksState = rememberTracksState(player, C.TRACK_TYPE_AUDIO)
    val externalAudioIds = audioTracksState.addedAudioTracks.map(ExternalAudioTrack::id)
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
            .padding(horizontal = 16.dp),
    ) {
        PanelOptionList(modifier = Modifier.selectableGroup()) {
            audioTracksState.tracks.forEachIndexed { index, track ->
                val externalAudioId = track.externalAudioTrackId(externalAudioIds)
                PanelOptionRow(
                    isSelected = track.isSelected,
                    text = track.mediaTrackGroup.getName(C.TRACK_TYPE_AUDIO, index),
                    description = if (externalAudioId != null) stringResource(R.string.external_audio_track) else null,
                    testTag = "item_audio_track_$index",
                    onClick = {
                        audioTracksState.switchTrack(index)
                        onDismiss()
                    },
                    trailingContent = if (externalAudioId != null) {
                        { contentColor ->
                            MiuixIconButton(
                                modifier = Modifier.testTag("btn_remove_audio_track_$index"),
                                onClick = { onRemoveAudioTrackClick(externalAudioId) },
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.Delete,
                                    contentDescription = stringResource(R.string.remove_audio_track),
                                    tint = contentColor,
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            PanelOptionRow(
                isSelected = audioTracksState.tracks.none { it.isSelected },
                text = stringResource(R.string.disable),
                testTag = "item_audio_track_disable",
                onClick = {
                    audioTracksState.switchTrack(-1)
                    onDismiss()
                },
            )
        }
        Spacer(modifier = Modifier.size(16.dp))
        PanelActionButton(
            modifier = Modifier.testTag("btn_add_audio_track"),
            text = stringResource(R.string.add_audio_track),
            onClick = {
                onSelectAudioTrackClick()
                onDismiss()
            },
        )
    }
}
