package one.only.player.feature.player

import android.content.res.Configuration
import android.view.InputDevice
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import java.util.Locale
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import one.only.player.core.common.Logger
import one.only.player.core.data.repository.ExternalSubtitleFontSource
import one.only.player.core.model.CenteredBufferingStyle
import one.only.player.core.model.PictureInPictureMode
import one.only.player.core.model.PlaybackMark
import one.only.player.core.model.PlayerControl
import one.only.player.core.model.PlayerControlSlot
import one.only.player.core.model.PlayerPreferences
import one.only.player.core.model.Video
import one.only.player.core.model.VolumeBrightnessBarStyle
import one.only.player.core.model.controllerAutoHideTimeoutSecondsOrNull
import one.only.player.core.model.isCentered
import one.only.player.core.model.playerControls
import one.only.player.core.model.slotOf
import one.only.player.core.ui.R as coreUiR
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AudioEqualizerPanel
import one.only.player.core.ui.components.AudioEqualizerPresetListContent
import one.only.player.core.ui.components.SavePresetNameDialog
import one.only.player.core.ui.components.SubtitleSettingsPage
import one.only.player.core.ui.components.VideoFilterPresetListContent
import one.only.player.core.ui.components.VideoFiltersPanel
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.copy
import one.only.player.core.ui.extensions.playerCornerControlsCapacity
import one.only.player.feature.player.cast.CastMediaSource
import one.only.player.feature.player.cast.CastPhase
import one.only.player.feature.player.cast.CastTransportState
import one.only.player.feature.player.extensions.externalSubtitleId
import one.only.player.feature.player.extensions.externalSubtitleIds
import one.only.player.feature.player.extensions.nameRes
import one.only.player.feature.player.extensions.noRippleClickable
import one.only.player.feature.player.extensions.seekByRequestedOffset
import one.only.player.feature.player.extensions.seekToRequestedPosition
import one.only.player.feature.player.extensions.toMessageResId
import one.only.player.feature.player.input.PlayerKeyboardController
import one.only.player.feature.player.model.VideoChapter
import one.only.player.feature.player.service.previewVideoFilters
import one.only.player.feature.player.service.showCustomPictureInPicture
import one.only.player.feature.player.state.AbLoopFeedback
import one.only.player.feature.player.state.ControlsVisibilityState
import one.only.player.feature.player.state.rememberBrightnessState
import one.only.player.feature.player.state.rememberChaptersState
import one.only.player.feature.player.state.rememberControlsVisibilityState
import one.only.player.feature.player.state.rememberErrorState
import one.only.player.feature.player.state.rememberMediaPresentationState
import one.only.player.feature.player.state.rememberMetadataState
import one.only.player.feature.player.state.rememberPictureInPictureState
import one.only.player.feature.player.state.rememberPlaylistState
import one.only.player.feature.player.state.rememberRotationState
import one.only.player.feature.player.state.rememberSeekGestureState
import one.only.player.feature.player.state.rememberSleepTimerState
import one.only.player.feature.player.state.rememberTapGestureState
import one.only.player.feature.player.state.rememberTracksState
import one.only.player.feature.player.state.rememberVideoZoomAndContentScaleState
import one.only.player.feature.player.state.rememberVolumeAndBrightnessGestureState
import one.only.player.feature.player.state.rememberVolumeState
import one.only.player.feature.player.ui.AddSubtitleContent
import one.only.player.feature.player.ui.AudioTrackSelectorContent
import one.only.player.feature.player.ui.CastPanelContent
import one.only.player.feature.player.ui.CastStageOverlay
import one.only.player.feature.player.ui.ChapterSwipeDirection
import one.only.player.feature.player.ui.ChapterSwitchIndicator
import one.only.player.feature.player.ui.ChaptersContent
import one.only.player.feature.player.ui.DecoderPrioritySelectorContent
import one.only.player.feature.player.ui.DoubleTapIndicator
import one.only.player.feature.player.ui.GestureIndicatorMotion
import one.only.player.feature.player.ui.LongPressSpeedOverlay
import one.only.player.feature.player.ui.LoopModeSelectorContent
import one.only.player.feature.player.ui.MenuMiniIslandContent
import one.only.player.feature.player.ui.MenuOverlayView
import one.only.player.feature.player.ui.MenuRootContent
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.MiniIslandTwinActions
import one.only.player.feature.player.ui.OnlineSubtitleLanguageContent
import one.only.player.feature.player.ui.OnlineSubtitleSearchContent
import one.only.player.feature.player.ui.PlaybackMarksContent
import one.only.player.feature.player.ui.PlaybackSpeedSelectorContent
import one.only.player.feature.player.ui.PlayerBufferingOverlay
import one.only.player.feature.player.ui.PlayerBufferingPresentation
import one.only.player.feature.player.ui.PlayerControlsView
import one.only.player.feature.player.ui.PlaylistContent
import one.only.player.feature.player.ui.SeekGestureIndicator
import one.only.player.feature.player.ui.ShuffleModeSelectorContent
import one.only.player.feature.player.ui.SleepTimerSelectorContent
import one.only.player.feature.player.ui.SmartSkipPanelContent
import one.only.player.feature.player.ui.SmartSkipUndoOverlayHost
import one.only.player.feature.player.ui.SubtitleConfiguration
import one.only.player.feature.player.ui.SubtitleDetailsContent
import one.only.player.feature.player.ui.SubtitlePreferencesPanel
import one.only.player.feature.player.ui.SubtitleSelectorContent
import one.only.player.feature.player.ui.SubtitleSyncContent
import one.only.player.feature.player.ui.ToggleOptionSelectorContent
import one.only.player.feature.player.ui.VideoContentScaleSelectorContent
import one.only.player.feature.player.ui.VideoInfoContent
import one.only.player.feature.player.ui.VolumeBrightnessOverlay
import one.only.player.feature.player.ui.controls.AbLoopFeedbackIndicator
import one.only.player.feature.player.ui.controls.ControlsBottomModernView
import one.only.player.feature.player.ui.controls.ControlsCenterModernView
import one.only.player.feature.player.ui.controls.ControlsTopModernView
import one.only.player.feature.player.ui.controls.KeyboardShortcutsOverlay
import one.only.player.feature.player.ui.controls.LocalPlayerInputHintsState
import one.only.player.feature.player.ui.controls.PlayerInputHintsState
import one.only.player.feature.player.ui.controls.UnlockControlsButton
import one.only.player.feature.player.ui.handleLoopAndSmartSkipDebugAction
import one.only.player.feature.player.ui.isStylePage
import one.only.player.feature.player.ui.panel.LocalPlayerBackdrop
import one.only.player.feature.player.ui.panel.LocalPlayerIndicatorAlpha
import one.only.player.feature.player.ui.panel.canUseFrostedBackdrop
import one.only.player.feature.player.ui.panel.playerTranslucentIndicatorSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import one.only.player.feature.player.ui.panelSizeTier
import one.only.player.feature.player.ui.panelTitle
import one.only.player.feature.player.ui.playerControlBindings
import one.only.player.feature.player.ui.rememberPlayerBufferingVisible
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

private const val TAG = "MediaPlayerScreen"
private const val GESTURE_PREFERENCE_SAVE_DEBOUNCE_MS = 300L
private const val CHAPTER_SWITCH_FEEDBACK_DURATION_MS = 1_400L
private const val AB_LOOP_FEEDBACK_DURATION_MS = 1_300L
private const val CAST_VOLUME_STEP = 5
private const val FROSTED_BACKDROP_REFRESH_INTERVAL_NS = 33_000_000L
private const val CONTROLS_SCRIM_ALPHA = 0.50f
private const val NON_BLUR_MENU_SCRIM_ALPHA = 0.35f

val LocalControlsVisibilityState = compositionLocalOf<ControlsVisibilityState?> { null }

internal data class LongPressOverlayUiState(
    val speed: Float,
    val speedText: String,
)

private sealed interface TopIndicatorState {
    data class Seek(
        val seekAmountMs: Long,
        val targetPositionMs: Long,
        val durationMs: Long,
    ) : TopIndicatorState

    data class Speed(
        val speed: Float,
        val speedText: String,
    ) : TopIndicatorState

    data class Chapter(
        val chapter: VideoChapter,
    ) : TopIndicatorState

    data class AbLoop(
        val feedback: AbLoopFeedback,
    ) : TopIndicatorState
}

internal fun resolveLongPressOverlayUiState(
    isLongPressGestureInAction: Boolean,
    isDebugLongPressOverlayVisible: Boolean,
    longPressSpeed: Float,
    shouldShowOverlay: Boolean,
): LongPressOverlayUiState? {
    if (!shouldShowOverlay && !isDebugLongPressOverlayVisible) return null
    if (!isLongPressGestureInAction && !isDebugLongPressOverlayVisible) return null

    return LongPressOverlayUiState(
        speed = longPressSpeed,
        speedText = String.format(Locale.US, "%.1fx", longPressSpeed),
    )
}

@OptIn(UnstableApi::class)
@Composable
internal fun MediaPlayerScreen(
    player: Player?,
    videoOutputGeneration: Long,
    viewModel: PlayerViewModel,
    subtitlePanelViewModel: SubtitlePanelViewModel,
    playerPreferences: PlayerPreferences,
    externalSubtitleFontSource: ExternalSubtitleFontSource?,
    modifier: Modifier = Modifier,
    onSelectSubtitleClick: () -> Unit,
    onSelectAudioTrackClick: () -> Unit = {},
    onRemoveAudioTrackClick: (String) -> Unit = {},
    onAddOnlineSubtitleClick: (String) -> Unit,
    onSaveSubtitleClick: (String) -> Unit,
    onRemoveSubtitleClick: (String) -> Unit,
    onUndoSubtitleRemoval: () -> Unit,
    onSaveSubtitleToLibrary: (String) -> Unit,
    onImportSubtitleFonts: () -> Unit,
    onImportSubtitleFontDirectory: () -> Unit,
    onSelectSubtitleDirectory: () -> Unit,
    onBackClick: () -> Unit,
    onPlayInBackgroundClick: () -> Unit,
    isTakingScreenshot: Boolean = false,
    onScreenshotClick: () -> Unit,
    onKeyboardEventHandlerChanged: ((KeyEvent) -> Boolean) -> Unit = {},
) {
    val volumeState = rememberVolumeState(
        player = player,
        shouldShowVolumePanelIfHeadsetIsOn = playerPreferences.shouldShowSystemVolumePanel,
        isVolumeBoostEnabled = playerPreferences.isVolumeBoostEnabled,
    )
    var menuRouteStack by remember { mutableStateOf<List<MenuRoute>>(emptyList()) }
    var isSubtitlePreviewing by remember { mutableStateOf(false) }
    var isAudioEqualizerAdvancedExpanded by remember { mutableStateOf(false) }
    val menuContentState = rememberSaveableStateHolder()
    player ?: return
    val subtitlePanelState by subtitlePanelViewModel.state.collectAsStateWithLifecycle()
    val isSubtitlePickerOpen by subtitlePanelViewModel.pickerOpen.collectAsStateWithLifecycle()
    val subtitleFontLibrary by subtitlePanelViewModel.fonts.collectAsStateWithLifecycle()
    val isAmbienceModeEnabled = playerPreferences.isAmbienceModeEnabled
    val playbackMarks by viewModel.playbackMarks.collectAsStateWithLifecycle()
    val onlineSubtitleSearch by viewModel.onlineSubtitleSearch.collectAsStateWithLifecycle()
    val pendingSubtitleExportUri by viewModel.pendingSubtitleExportUri.collectAsStateWithLifecycle()
    val metadataState = rememberMetadataState(player)
    val videoTracksState = rememberTracksState(player, C.TRACK_TYPE_VIDEO)
    val subtitleTracksState = rememberTracksState(player, C.TRACK_TYPE_TEXT)
    val selectedSubtitleId = subtitleTracksState.tracks
        .firstOrNull { it.isSelected }
        ?.externalSubtitleId(player.externalSubtitleIds())
    val chaptersState = rememberChaptersState(player)
    val mediaPresentationState = rememberMediaPresentationState(player)
    val controlsVisibilityState = rememberControlsVisibilityState(
        player = player,
        hideAfter = playerPreferences.controllerAutoHideTimeoutSecondsOrNull()?.seconds,
    )
    val tapGestureState = rememberTapGestureState(
        player = player,
        doubleTapGesture = playerPreferences.doubleTapGesture,
        seekIncrementMillis = playerPreferences.seekIncrement.seconds.inWholeMilliseconds,
        shouldUseLongPressGesture = playerPreferences.shouldUseLongPressControls,
        shouldUseLongPressVariableSpeed = playerPreferences.shouldUseLongPressVariableSpeed,
        longPressSpeed = playerPreferences.longPressControlsSpeed,
    )
    val seekGestureState = rememberSeekGestureState(
        player = player,
        sensitivity = playerPreferences.seekSensitivity,
        isSeekGestureEnabled = playerPreferences.shouldUseSeekControls,
        isSeekPreviewFrameEnabled = playerPreferences.isSeekPreviewFrameEnabled,
    )
    val abLoopState = viewModel.abLoopState
    val smartSkipState = viewModel.smartSkipState
    DisposableEffect(abLoopState, smartSkipState, seekGestureState) {
        abLoopState.updateSeekingProvider { seekGestureState.isSeeking }
        smartSkipState.updateSeekingProvider { seekGestureState.isSeeking }
        onDispose {
            abLoopState.updateSeekingProvider { false }
            abLoopState.updateDraggingHandle(false)
            smartSkipState.updateSeekingProvider { false }
        }
    }
    LaunchedEffect(abLoopState.feedbackSequence) {
        if (abLoopState.feedback == null) return@LaunchedEffect
        delay(AB_LOOP_FEEDBACK_DURATION_MS)
        abLoopState.clearFeedback()
    }
    val pictureInPictureState = rememberPictureInPictureState(
        player = player,
        shouldAutoEnter = playerPreferences.shouldAutoEnterPip &&
            playerPreferences.pictureInPictureMode == PictureInPictureMode.NATIVE &&
            pendingSubtitleExportUri == null &&
            !isSubtitlePickerOpen,
    )
    val videoZoomAndContentScaleState = rememberVideoZoomAndContentScaleState(
        player = player,
        initialContentScale = playerPreferences.playerVideoZoom,
        isZoomGestureEnabled = playerPreferences.shouldUseZoomControls,
        isPanGestureEnabled = playerPreferences.isPanGestureEnabled,
        onEvent = viewModel::onVideoZoomEvent,
    )
    val brightnessState = rememberBrightnessState()
    val volumeAndBrightnessGestureState = rememberVolumeAndBrightnessGestureState(
        volumeState = volumeState,
        brightnessState = brightnessState,
        isVolumeGestureEnabled = playerPreferences.isVolumeSwipeGestureEnabled,
        isBrightnessGestureEnabled = playerPreferences.isBrightnessSwipeGestureEnabled,
        volumeGestureSensitivity = playerPreferences.volumeGestureSensitivity,
        brightnessGestureSensitivity = playerPreferences.brightnessGestureSensitivity,
    )
    val rotationState = rememberRotationState(
        player = player,
        preferences = playerPreferences,
        onLastScreenOrientationChange = viewModel::updateLastPlayerScreenOrientation,
    )
    var restoredVolumeMediaItemIndex by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastSavedVolumePercentage by remember { mutableIntStateOf(volumeState.volumePercentage) }
    var pendingRestoredVolumePercentage by remember { mutableStateOf<Int?>(null) }
    var chapterSwitchFeedback by remember { mutableStateOf<VideoChapter?>(null) }
    val errorState = rememberErrorState(player = player)
    val castState by viewModel.castSessionManager.state.collectAsStateWithLifecycle()
    var pendingCastSeekPosition by remember { mutableStateOf<Long?>(null) }
    var lastPushedCastMediaId by remember { mutableStateOf<String?>(null) }

    fun currentCastMediaSource(): CastMediaSource? {
        val mediaItem = player.currentMediaItem ?: return null
        val uri = mediaItem.localConfiguration?.uri ?: mediaItem.requestMetadata.mediaUri ?: return null
        val title = metadataState.title?.takeIf { it.isNotBlank() }
            ?: mediaItem.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment
            ?: "Video"
        return CastMediaSource(
            uri = uri,
            title = title,
            mimeType = mediaItem.localConfiguration?.mimeType,
            durationMs = mediaPresentationState.duration.coerceAtLeast(0L),
        )
    }

    fun disconnectCastAndResumeLocal() {
        val resumePositionMs = viewModel.castSessionManager.disconnect()
        pendingCastSeekPosition = null
        lastPushedCastMediaId = null
        if (resumePositionMs > 0L) {
            player.seekToRequestedPosition(resumePositionMs)
        }
        player.play()
        controlsVisibilityState.showControls()
    }

    LaunchedEffect(castState.isRemoteControlled) {
        if (castState.isRemoteControlled && player.isPlaying) {
            player.pause()
        }
        if (castState.isCastingActive) {
            lastPushedCastMediaId = player.currentMediaItem?.mediaId
            if (menuRouteStack.lastOrNull() == MenuRoute.Cast) {
                isSubtitlePreviewing = false
                menuRouteStack = emptyList()
                controlsVisibilityState.showControls()
            }
        }
    }

    LaunchedEffect(castState.isCastingActive, player.currentMediaItem?.mediaId) {
        if (!castState.isCastingActive) return@LaunchedEffect
        val mediaId = player.currentMediaItem?.mediaId ?: return@LaunchedEffect
        if (lastPushedCastMediaId == null) {
            lastPushedCastMediaId = mediaId
            return@LaunchedEffect
        }
        if (mediaId != lastPushedCastMediaId) {
            lastPushedCastMediaId = mediaId
            currentCastMediaSource()?.let { source ->
                viewModel.castSessionManager.pushMedia(source, startPositionMs = 0L)
            }
        }
    }

    LaunchedEffect(chapterSwitchFeedback) {
        if (chapterSwitchFeedback == null) return@LaunchedEffect
        delay(CHAPTER_SWITCH_FEEDBACK_DURATION_MS)
        chapterSwitchFeedback = null
    }

    DisposableEffect(player) {
        viewModel.updatePlaybackMarkMediaItem(player.currentMediaItem)
        viewModel.updateOnlineSubtitleMediaItem(player.currentMediaItem, player.mediaMetadata.title?.toString())
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int,
            ) {
                viewModel.updatePlaybackMarkMediaItem(mediaItem)
                viewModel.updateOnlineSubtitleMediaItem(mediaItem, player.mediaMetadata.title?.toString())
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
        }
    }

    LaunchedEffect(metadataState.title) {
        viewModel.updateOnlineSubtitleMediaItem(player.currentMediaItem, metadataState.title)
    }

    LaunchedEffect(subtitleTracksState.addedSubtitleIds, selectedSubtitleId) {
        viewModel.updateAddedOnlineSubtitles(
            addedSubtitleIds = subtitleTracksState.addedSubtitleIds,
            selectedSubtitleId = selectedSubtitleId,
        )
    }

    LaunchedEffect(pictureInPictureState.isInPictureInPictureMode) {
        if (pictureInPictureState.isInPictureInPictureMode) {
            controlsVisibilityState.hideControls()
            brightnessState.suspendBrightnessOverride()
        } else {
            brightnessState.resumeBrightnessOverride()
        }
    }

    LaunchedEffect(tapGestureState.isLongPressGestureInAction) {
        if (tapGestureState.isLongPressGestureInAction) {
            controlsVisibilityState.hideControls()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (playerPreferences.shouldRememberPlayerBrightness) {
            brightnessState.setBrightness(playerPreferences.playerBrightness)
        }
        if (playerPreferences.shouldRememberPlayerVolume && restoredVolumeMediaItemIndex != player.currentMediaItemIndex) {
            restoredVolumeMediaItemIndex = player.currentMediaItemIndex
            val savedVolumePercentage = playerPreferences.playerVolumePercentage
            val restoredVolumePercentage = savedVolumePercentage.coerceAtMost(playerPreferences.maxInitialPlayerVolumePercentage)
            Logger.debug(
                TAG,
                "Restore player volume: saved=$savedVolumePercentage, " +
                    "limit=${playerPreferences.maxInitialPlayerVolumePercentage}, applied=$restoredVolumePercentage",
            )
            volumeState.updateVolumePercentage(restoredVolumePercentage)
            pendingRestoredVolumePercentage = volumeState.volumePercentage
        }
    }

    var lastSavedBrightness by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(brightnessState.currentBrightness) {
        if (!playerPreferences.shouldRememberPlayerBrightness) return@LaunchedEffect
        if (lastSavedBrightness == brightnessState.currentBrightness) return@LaunchedEffect
        delay(GESTURE_PREFERENCE_SAVE_DEBOUNCE_MS)
        lastSavedBrightness = brightnessState.currentBrightness
        viewModel.updatePlayerBrightness(brightnessState.currentBrightness)
    }

    LaunchedEffect(volumeState.volumePercentage) {
        if (!playerPreferences.shouldRememberPlayerVolume) return@LaunchedEffect
        if (pendingRestoredVolumePercentage == volumeState.volumePercentage) {
            pendingRestoredVolumePercentage = null
            lastSavedVolumePercentage = volumeState.volumePercentage
            return@LaunchedEffect
        }
        pendingRestoredVolumePercentage = null
        if (lastSavedVolumePercentage == volumeState.volumePercentage) return@LaunchedEffect

        delay(GESTURE_PREFERENCE_SAVE_DEBOUNCE_MS)
        lastSavedVolumePercentage = volumeState.volumePercentage
        viewModel.updatePlayerVolume(volumeState.volumePercentage)
    }

    val latestShouldRememberBrightness by rememberUpdatedState(playerPreferences.shouldRememberPlayerBrightness)
    val latestShouldRememberVolume by rememberUpdatedState(playerPreferences.shouldRememberPlayerVolume)
    DisposableEffect(brightnessState, volumeState) {
        onDispose {
            // 销毁时直接读取最新状态对象，同帧手势未重组时写回的也是最新值。
            val finalBrightness = brightnessState.currentBrightness
            if (latestShouldRememberBrightness && lastSavedBrightness != finalBrightness) {
                lastSavedBrightness = finalBrightness
                viewModel.updatePlayerBrightness(finalBrightness)
            }
            val finalVolume = volumeState.volumePercentage
            if (
                latestShouldRememberVolume &&
                pendingRestoredVolumePercentage != finalVolume &&
                lastSavedVolumePercentage != finalVolume
            ) {
                lastSavedVolumePercentage = finalVolume
                viewModel.updatePlayerVolume(finalVolume)
            }
        }
    }

    val floatingPanelState = viewModel.floatingPanelState
    val playlistState = rememberPlaylistState(player)
    var currentVideoInfo by remember { mutableStateOf<Video?>(null) }
    val currentMediaUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
        ?: player.currentMediaItem?.requestMetadata?.mediaUri?.toString()
    LaunchedEffect(menuRouteStack.lastOrNull(), currentMediaUri) {
        if (menuRouteStack.lastOrNull() != MenuRoute.VideoInfo) return@LaunchedEffect
        currentVideoInfo = null
        currentVideoInfo = currentMediaUri?.let { viewModel.getVideoByUri(it) }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val isTv = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val shouldShowPlayerTitle = !isPortrait
    val cornerControlsCapacity = playerCornerControlsCapacity(
        isPortrait = isPortrait,
        controlsLayout = playerPreferences.controlsLayout,
    )
    val sleepTimerState = rememberSleepTimerState(player = player)
    var shouldShowOverlay by remember { mutableStateOf(false) }
    var shouldAttachActivityVideoOutput by remember { mutableStateOf(true) }
    var subtitleStylePreviewPreferences by remember { mutableStateOf<PlayerPreferences?>(null) }
    var isVideoMirrored by remember { mutableStateOf(false) }
    var isDebugBufferingPreviewVisible by remember { mutableStateOf(false) }
    var isSaveFilterPresetDialogVisible by remember { mutableStateOf(false) }
    var isSaveEqualizerPresetDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(metadataState.isVideoEffectsAvailable) {
        if (metadataState.isVideoEffectsAvailable) return@LaunchedEffect
        menuRouteStack = menuRouteStack.takeWhile { it != MenuRoute.VideoFilters }
        isSaveFilterPresetDialogVisible = false
    }
    val activePlayerPreferences = subtitleStylePreviewPreferences ?: playerPreferences
    val videoFiltersUnavailableMessage = stringResource(coreUiR.string.video_filters_unavailable)
    fun updateSubtitleStyle(preferences: PlayerPreferences) {
        subtitleStylePreviewPreferences = preferences
        viewModel.updateSubtitleStyle(preferences)
    }
    fun openOverlayPanel(target: MenuRoute) {
        isSubtitlePreviewing = false
        controlsVisibilityState.hideControls()
        menuRouteStack = if (target == MenuRoute.Subtitle || target == MenuRoute.SubtitlePreferences(SubtitleSettingsPage.STYLE)) {
            listOf(MenuRoute.Root, target)
        } else {
            listOf(target)
        }
    }
    val showVideoFilters = {
        if (metadataState.isVideoEffectsAvailable) {
            openOverlayPanel(MenuRoute.VideoFilters)
        } else {
            Toast.makeText(context, videoFiltersUnavailableMessage, Toast.LENGTH_SHORT).show()
        }
    }
    fun addPlaybackMark() {
        viewModel.addPlaybackMark(
            mediaItem = player.currentMediaItem,
            positionMs = player.currentPosition,
            durationMs = player.duration,
        )
        controlsVisibilityState.showControls()
    }
    fun updateVideoFilters(preferences: PlayerPreferences) {
        (player as? androidx.media3.session.MediaController)?.previewVideoFilters(preferences)
        viewModel.updateVideoFilters(preferences)
    }
    fun enterPictureInPicture() {
        when (playerPreferences.pictureInPictureMode) {
            PictureInPictureMode.NATIVE -> {
                if (!pictureInPictureState.hasPipPermission) {
                    Toast.makeText(context, coreUiR.string.enable_pip_from_settings, Toast.LENGTH_SHORT).show()
                    pictureInPictureState.openPictureInPictureSettings()
                } else {
                    pictureInPictureState.enterPictureInPictureMode()
                }
            }

            PictureInPictureMode.CUSTOM -> {
                if (!pictureInPictureState.hasCustomPipPermission) {
                    Toast.makeText(context, coreUiR.string.enable_custom_pip_from_settings, Toast.LENGTH_SHORT).show()
                    pictureInPictureState.openCustomPictureInPictureSettings()
                    return
                }
                val controller = player as? MediaController ?: return
                scope.launch {
                    shouldAttachActivityVideoOutput = false
                    withFrameNanos { }
                    val result = controller.showCustomPictureInPicture().await()
                    if (result.resultCode == androidx.media3.session.SessionResult.RESULT_SUCCESS) {
                        onPlayInBackgroundClick()
                    } else {
                        shouldAttachActivityVideoOutput = true
                        Toast.makeText(context, coreUiR.string.enable_custom_pip_from_settings, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    fun dismissOverlay() {
        isSubtitlePreviewing = false
        menuRouteStack = emptyList()
    }
    fun seekToPlaybackMark(mark: PlaybackMark) {
        smartSkipState.onManualSeekCommitted(mark.positionMs)
        player.seekToRequestedPosition(mark.positionMs)
        dismissOverlay()
        controlsVisibilityState.showControls()
    }

    fun seekToChapter(chapter: VideoChapter) {
        smartSkipState.onManualSeekCommitted(chapter.startTimeMs)
        chaptersState.seekTo(chapter.index)
        dismissOverlay()
        controlsVisibilityState.showControls()
    }

    fun switchChapter(direction: ChapterSwipeDirection): Boolean {
        val chapter = when (direction) {
            ChapterSwipeDirection.PREVIOUS -> chaptersState.seekToPrevious(mediaPresentationState.position)
            ChapterSwipeDirection.NEXT -> chaptersState.seekToNext(mediaPresentationState.position)
        } ?: return false
        chapterSwitchFeedback = chapter
        return true
    }

    fun setControlsLocked(isLocked: Boolean) {
        controlsVisibilityState.showControls()
        if (isLocked) {
            controlsVisibilityState.lockControls()
        } else {
            controlsVisibilityState.unlockControls()
        }
    }

    fun setMuted(isMuted: Boolean) {
        if (castState.isCastingActive) {
            viewModel.castSessionManager.setTvMuted(isMuted)
            return
        }
        if (volumeState.isMuted == isMuted) return

        volumeState.toggleMute()
    }

    fun setAmbienceModeEnabled(
        isEnabled: Boolean,
        shouldShowControls: Boolean = true,
    ) {
        Logger.info(TAG, "Ambience mode set enabled=$isEnabled showControls=$shouldShowControls")
        viewModel.updateAmbienceModeEnabled(isEnabled)
        if (shouldShowControls) {
            controlsVisibilityState.showControls()
        }
    }

    fun toggleAmbienceMode(shouldShowControls: Boolean = true) {
        setAmbienceModeEnabled(
            isEnabled = !isAmbienceModeEnabled,
            shouldShowControls = shouldShowControls,
        )
    }

    fun setVideoMirrored(isMirrored: Boolean) {
        isVideoMirrored = isMirrored
    }

    fun popMenuRoute() {
        if (menuRouteStack.size > 1) {
            menuContentState.removeState(menuRouteStack.last().toString())
            menuRouteStack = menuRouteStack.dropLast(1)
        } else {
            menuRouteStack = emptyList()
        }
    }
    fun navigateToMenuRoute(target: MenuRoute) {
        if (target == MenuRoute.VideoFilters) {
            if (!metadataState.isVideoEffectsAvailable) {
                Toast.makeText(context, videoFiltersUnavailableMessage, Toast.LENGTH_SHORT).show()
                return
            }
        }
        menuRouteStack = menuRouteStack + target
    }

    fun openAbLoop() {
        if (castState.isCastingActive) return
        if (!abLoopState.isActive) {
            abLoopState.activate(
                durationMs = mediaPresentationState.duration,
                currentPositionMs = mediaPresentationState.position,
            )
        }
        if (abLoopState.isActive) {
            controlsVisibilityState.showControls()
        }
    }

    fun toggleAbLoop() {
        if (castState.isCastingActive) return
        if (abLoopState.isActive) {
            abLoopState.deactivate()
        } else {
            openAbLoop()
        }
    }

    val controlBindings = playerControlBindings(
        isPipSupported = pictureInPictureState.isPipSupported,
        isTakingScreenshot = isTakingScreenshot,
        hasChapters = chaptersState.chapters.isNotEmpty(),
        isSmartSkipEnabled = smartSkipState.isEnabled,
        isCastingActive = castState.isCastingActive,
        isCastConnecting = castState.isConnecting,
        isAbLoopActive = abLoopState.isActive,
        onRotate = { rotationState.rotate() },
        onPictureInPicture = ::enterPictureInPicture,
        onScreenshot = onScreenshotClick,
        onPlayInBackground = onPlayInBackgroundClick,
        onToggleControlsLock = { setControlsLocked(!controlsVisibilityState.isControlsLocked) },
        onToggleAbLoop = ::toggleAbLoop,
    )
    val inputHintsState = remember { PlayerInputHintsState() }
    var isShortcutsOverlayVisible by remember { mutableStateOf(false) }
    var shouldRequestInitialControlFocus by remember { mutableStateOf(false) }
    var keyboardFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var keyboardFeedbackTick by remember { mutableIntStateOf(0) }
    val mutedLabel = stringResource(coreUiR.string.player_muted_indicator)
    val unmutedLabel = stringResource(coreUiR.string.player_unmuted_indicator)

    fun showKeyboardFeedback(message: String) {
        keyboardFeedbackMessage = message
        keyboardFeedbackTick++
    }

    LaunchedEffect(keyboardFeedbackTick) {
        if (keyboardFeedbackMessage == null) return@LaunchedEffect
        delay(1200)
        keyboardFeedbackMessage = null
    }

    LaunchedEffect(
        controlsVisibilityState.isControlsVisible,
        shouldRequestInitialControlFocus,
        controlsVisibilityState.isControlsLocked,
        menuRouteStack.isEmpty(),
    ) {
        if (
            shouldRequestInitialControlFocus &&
            controlsVisibilityState.isControlsVisible &&
            !controlsVisibilityState.isControlsLocked &&
            menuRouteStack.isEmpty()
        ) {
            withFrameNanos {}
            runCatching { inputHintsState.primaryPlayFocusRequester.requestFocus() }
            shouldRequestInitialControlFocus = false
        }
    }

    LaunchedEffect(
        controlsVisibilityState.isUnlockButtonVisible,
        inputHintsState.isKeyboardOrRemoteMode,
    ) {
        if (controlsVisibilityState.isUnlockButtonVisible && inputHintsState.isKeyboardOrRemoteMode) {
            withFrameNanos {}
            runCatching { inputHintsState.unlockFocusRequester.requestFocus() }
        }
    }

    val keyboardInteractionEnabledState = rememberUpdatedState(
        menuRouteStack.isEmpty() &&
            !controlsVisibilityState.isControlsLocked,
    )
    val currentShortcutsVisibleState = rememberUpdatedState(isShortcutsOverlayVisible)
    val seekIncrementState = rememberUpdatedState(playerPreferences.seekIncrement.seconds.inWholeMilliseconds)
    val currentPlayerState = rememberUpdatedState(player)
    val currentCastState = rememberUpdatedState(castState)
    val currentTapGestureState = rememberUpdatedState(tapGestureState)
    val currentControlsVisibilityState = rememberUpdatedState(controlsVisibilityState)
    val currentVolumeState = rememberUpdatedState(volumeState)
    val currentMutedLabel = rememberUpdatedState(mutedLabel)
    val currentUnmutedLabel = rememberUpdatedState(unmutedLabel)
    val keyboardController = remember {
        PlayerKeyboardController(
            isControlsVisible = { currentControlsVisibilityState.value.isControlsVisible },
            isShortcutsOverlayVisible = { currentShortcutsVisibleState.value },
            onShowControlsForFocus = {
                inputHintsState.markKeyboardOrRemoteActive()
                shouldRequestInitialControlFocus = true
                currentControlsVisibilityState.value.showControls()
            },
            onHideControls = {
                currentControlsVisibilityState.value.hideControls()
            },
            onKeepControlsVisible = {
                currentControlsVisibilityState.value.showControls()
            },
            onSeekBackward = {
                val seconds = (seekIncrementState.value / 1000L).coerceAtLeast(1L)
                if (currentCastState.value.isCastingActive) {
                    val targetMs = (currentCastState.value.positionMs - seekIncrementState.value).coerceAtLeast(0L)
                    viewModel.castSessionManager.seekTo(targetMs)
                    showKeyboardFeedback("-${seconds}s")
                    return@PlayerKeyboardController
                }
                Logger.debug(TAG, "Keyboard seek: offsetMs=${-seekIncrementState.value}")
                currentPlayerState.value.seekByRequestedOffset(-seekIncrementState.value)
                showKeyboardFeedback("-${seconds}s")
            },
            onSeekForward = {
                val seconds = (seekIncrementState.value / 1000L).coerceAtLeast(1L)
                if (currentCastState.value.isCastingActive) {
                    val targetMs = currentCastState.value.positionMs + seekIncrementState.value
                    viewModel.castSessionManager.seekTo(targetMs)
                    showKeyboardFeedback("+${seconds}s")
                    return@PlayerKeyboardController
                }
                Logger.debug(TAG, "Keyboard seek: offsetMs=${seekIncrementState.value}")
                currentPlayerState.value.seekByRequestedOffset(seekIncrementState.value)
                showKeyboardFeedback("+${seconds}s")
            },
            onIncreaseVolume = {
                if (currentCastState.value.isCastingActive) {
                    viewModel.castSessionManager.stepTvVolume(CAST_VOLUME_STEP)
                    return@PlayerKeyboardController
                }
                currentVolumeState.value.increaseVolume(shouldShowVolumePanel = true)
            },
            onDecreaseVolume = {
                if (currentCastState.value.isCastingActive) {
                    viewModel.castSessionManager.stepTvVolume(-CAST_VOLUME_STEP)
                    return@PlayerKeyboardController
                }
                currentVolumeState.value.decreaseVolume(shouldShowVolumePanel = true)
            },
            onToggleMute = {
                if (currentCastState.value.isCastingActive) {
                    val nextMuted = !currentCastState.value.isTvMuted
                    viewModel.castSessionManager.setTvMuted(nextMuted)
                    showKeyboardFeedback(if (nextMuted) currentMutedLabel.value else currentUnmutedLabel.value)
                    return@PlayerKeyboardController
                }
                currentVolumeState.value.toggleMute()
                val nowMuted = currentVolumeState.value.isMuted
                showKeyboardFeedback(if (nowMuted) currentMutedLabel.value else currentUnmutedLabel.value)
            },
            onTogglePlayPause = {
                if (currentCastState.value.isCastingActive) {
                    viewModel.castSessionManager.togglePlayPause()
                    currentControlsVisibilityState.value.showControls()
                    return@PlayerKeyboardController
                }
                if (currentPlayerState.value.isPlaying) {
                    currentPlayerState.value.pause()
                } else {
                    currentPlayerState.value.play()
                }
                currentControlsVisibilityState.value.showControls()
            },
            onPlay = {
                if (currentCastState.value.isCastingActive) {
                    if (currentCastState.value.transportState != CastTransportState.PLAYING) {
                        viewModel.castSessionManager.togglePlayPause()
                    }
                } else {
                    currentPlayerState.value.play()
                }
                currentControlsVisibilityState.value.showControls()
            },
            onPause = {
                if (currentCastState.value.isCastingActive) {
                    if (currentCastState.value.transportState == CastTransportState.PLAYING) {
                        viewModel.castSessionManager.togglePlayPause()
                    }
                } else {
                    currentPlayerState.value.pause()
                }
                currentControlsVisibilityState.value.showControls()
            },
            onSeekPrevious = {
                if (currentPlayerState.value.hasPreviousMediaItem()) {
                    currentPlayerState.value.seekToPrevious()
                    currentControlsVisibilityState.value.showControls()
                }
            },
            onSeekNext = {
                if (currentPlayerState.value.hasNextMediaItem()) {
                    currentPlayerState.value.seekToNext()
                    currentControlsVisibilityState.value.showControls()
                }
            },
            onOpenMenu = {
                currentControlsVisibilityState.value.hideControls()
                menuRouteStack = listOf(MenuRoute.Root)
            },
            onOpenVideoInfo = {
                openOverlayPanel(MenuRoute.VideoInfo)
            },
            onOpenSubtitles = {
                openOverlayPanel(MenuRoute.Subtitle)
            },
            onOpenAudioTracks = {
                openOverlayPanel(MenuRoute.Audio)
            },
            onToggleLock = {
                setControlsLocked(!currentControlsVisibilityState.value.isControlsLocked)
            },
            onToggleShortcutsOverlay = {
                isShortcutsOverlayVisible = !isShortcutsOverlayVisible
            },
            onDismissShortcutsOverlay = {
                isShortcutsOverlayVisible = false
            },
            onStartTemporarySpeed = {
                if (currentCastState.value.isCastingActive) return@PlayerKeyboardController false
                val didStart = currentTapGestureState.value.handleKeyboardLongPress()
                if (didStart) {
                    currentControlsVisibilityState.value.hideControls()
                }
                didStart
            },
            onStopTemporarySpeed = {
                currentTapGestureState.value.handleOnLongPressRelease()
            },
        )
    }
    val keyboardEventHandler: (KeyEvent) -> Boolean = keyboardHandler@{ event ->
        // 系统返回键与返回手势统一交给 BackHandler，遥控器方向键设备保留按键处理。
        if (event.keyCode == KeyEvent.KEYCODE_BACK && !event.isFromSource(InputDevice.SOURCE_DPAD)) {
            return@keyboardHandler false
        }
        if (event.action == KeyEvent.ACTION_DOWN && isRemoteOrKeyboardNavKey(event.keyCode)) {
            inputHintsState.markKeyboardOrRemoteActive()
        }
        if (currentCastState.value.isCastingActive && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    viewModel.castSessionManager.stepTvVolume(CAST_VOLUME_STEP)
                    return@keyboardHandler true
                }

                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    viewModel.castSessionManager.stepTvVolume(-CAST_VOLUME_STEP)
                    return@keyboardHandler true
                }

                KeyEvent.KEYCODE_VOLUME_MUTE -> {
                    viewModel.castSessionManager.toggleTvMuted()
                    return@keyboardHandler true
                }
            }
        }
        if (!keyboardInteractionEnabledState.value) {
            if (isShortcutsOverlayVisible) {
                return@keyboardHandler keyboardController.handleKeyEvent(event)
            }
            if (controlsVisibilityState.isControlsLocked) {
                if (event.keyCode == KeyEvent.KEYCODE_L && event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    setControlsLocked(false)
                    return@keyboardHandler true
                }
                val isConfirmKey = event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    event.keyCode == KeyEvent.KEYCODE_ENTER ||
                    event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (isConfirmKey && !controlsVisibilityState.isUnlockButtonVisible) {
                    if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                        controlsVisibilityState.showUnlockButton(4.seconds)
                    }
                    return@keyboardHandler true
                }
            }
            return@keyboardHandler false
        }
        keyboardController.handleKeyEvent(event)
    }
    val longPressOverlayUiState = resolveLongPressOverlayUiState(
        isLongPressGestureInAction = tapGestureState.isLongPressGestureInAction,
        isDebugLongPressOverlayVisible = playerPreferences.isDebugLongPressOverlayVisible,
        longPressSpeed = tapGestureState.currentLongPressSpeed,
        shouldShowOverlay = shouldShowOverlay,
    )
    val activeSeekAmountMs = seekGestureState.seekAmount
    val hasSeekGestureIndicator = activeSeekAmountMs != null
    val speedOverlayUiState = longPressOverlayUiState.takeIf { !hasSeekGestureIndicator }
    val isLongPressIndicatorVisible = speedOverlayUiState != null
    val isChapterFeedbackVisible = chapterSwitchFeedback != null &&
        !hasSeekGestureIndicator &&
        !isLongPressIndicatorVisible
    val isAbLoopFeedbackVisible = chapterSwitchFeedback == null &&
        !hasSeekGestureIndicator &&
        !isLongPressIndicatorVisible &&
        abLoopState.feedback != null
    // 进度指示、长按倍速或非预览菜单/锁屏/画中画期间，立即触发退出动画并清空音量/亮度条状态。
    val isMenuPanelVisible = menuRouteStack.isNotEmpty() && !isSubtitlePreviewing
    val isTopVolumeBrightnessActive = playerPreferences.volumeBrightnessBarStyle != VolumeBrightnessBarStyle.MECHANICAL_DIAL &&
        volumeAndBrightnessGestureState.activeGesture != null
    val shouldHideVolumeBrightnessOverlay = hasSeekGestureIndicator ||
        (tapGestureState.isLongPressGestureInAction && longPressOverlayUiState != null) ||
        controlsVisibilityState.isControlsLocked ||
        pictureInPictureState.isInPictureInPictureMode ||
        isMenuPanelVisible

    val shouldClearOneShotFeedback = hasSeekGestureIndicator || isLongPressIndicatorVisible || isTopVolumeBrightnessActive
    LaunchedEffect(shouldClearOneShotFeedback) {
        if (shouldClearOneShotFeedback) {
            chapterSwitchFeedback = null
            abLoopState.clearFeedback()
        }
    }
    val shouldShowControlsScrim = controlsVisibilityState.isControlsVisible &&
        !controlsVisibilityState.isControlsLocked

    LaunchedEffect(shouldHideVolumeBrightnessOverlay) {
        if (shouldHideVolumeBrightnessOverlay) {
            volumeAndBrightnessGestureState.dismiss()
        }
    }

    LaunchedEffect(playerPreferences) {
        if (subtitleStylePreviewPreferences?.hasSameSubtitleStyle(playerPreferences) == true) {
            subtitleStylePreviewPreferences = null
        }
    }

    LaunchedEffect(
        tapGestureState.isLongPressGestureInAction,
        tapGestureState.longPressSpeedChangeCount,
    ) {
        if (!tapGestureState.isLongPressGestureInAction) {
            shouldShowOverlay = false
            return@LaunchedEffect
        }

        shouldShowOverlay = true
        delay(3.seconds)
        shouldShowOverlay = false
    }

    SideEffect {
        onKeyboardEventHandlerChanged(keyboardEventHandler)
    }

    DisposableEffect(Unit) {
        onDispose {
            onKeyboardEventHandlerChanged { false }
        }
    }

    fun stressPanZoom(extras: android.os.Bundle?) {
        val iterations = extras?.getString("value")?.toIntOrNull()
            ?: extras?.getInt("value", 0)?.takeIf { it > 0 }
            ?: 80
        val intervalMs = extras?.getString("interval_ms")?.toLongOrNull()
            ?: extras?.getLong("interval_ms", 0L)?.takeIf { it > 0L }
            ?: 8L
        scope.launch {
            repeat(iterations) { i ->
                val left = i * 2
                val top = i
                val right = left + 1600 + (i % 7)
                val bottom = top + 900 + (i % 5)
                pictureInPictureState.updateVideoViewRect(android.graphics.Rect(left, top, right, bottom))
                delay(intervalMs)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun android.os.Bundle?.longValue(key: String): Long? {
        if (this == null || !containsKey(key)) return null
        return when (val rawValue = get(key)) {
            is Long -> rawValue
            is Int -> rawValue.toLong()
            is Number -> rawValue.toLong()
            is String -> rawValue.toLongOrNull()
            else -> null
        }
    }

    fun markIdFrom(extras: android.os.Bundle?): Long? = extras.longValue("id") ?: extras.longValue("value")

    fun markPositionFrom(extras: android.os.Bundle?): Long? = extras.longValue("value")

    fun handleDebugPlayerAction(action: String, extras: android.os.Bundle?): Boolean {
        when (action) {
            PlayerDebugCommandBridge.ACTION_BACK -> onBackClick()

            PlayerDebugCommandBridge.ACTION_ROTATE -> rotationState.rotate()

            PlayerDebugCommandBridge.ACTION_TOGGLE_AMBIENCE -> toggleAmbienceMode()

            PlayerDebugCommandBridge.ACTION_TOGGLE_MIRROR -> isVideoMirrored = !isVideoMirrored

            PlayerDebugCommandBridge.ACTION_SHOW_CONTROLS -> controlsVisibilityState.showControls()

            PlayerDebugCommandBridge.ACTION_HIDE_CONTROLS -> controlsVisibilityState.hideControls()

            PlayerDebugCommandBridge.ACTION_BUFFERING_PREVIEW -> {
                val targetEnabled = extras?.takeIf { it.containsKey("enabled") }?.getBoolean("enabled")
                    ?: extras?.getString("value")?.let { it.trim().toBooleanStrictOrNull() ?: return false }
                    ?: !isDebugBufferingPreviewVisible
                isDebugBufferingPreviewVisible = targetEnabled
                extras?.putString("value", targetEnabled.toString())
            }

            PlayerDebugCommandBridge.ACTION_SHOW_PLAYLIST -> openOverlayPanel(MenuRoute.Playlist)

            PlayerDebugCommandBridge.ACTION_SHOW_SPEED -> openOverlayPanel(MenuRoute.PlaybackSpeed)

            PlayerDebugCommandBridge.ACTION_SHOW_AUDIO -> openOverlayPanel(MenuRoute.Audio)

            PlayerDebugCommandBridge.ACTION_SHOW_SUBTITLE -> openOverlayPanel(MenuRoute.Subtitle)
            PlayerDebugCommandBridge.ACTION_SHOW_SUBTITLE_STYLE -> openOverlayPanel(MenuRoute.SubtitlePreferences(SubtitleSettingsPage.STYLE))

            PlayerDebugCommandBridge.ACTION_SUBTITLE_SAVE -> {
                val index = extras?.getString("value")?.toIntOrNull() ?: return false
                val track = subtitleTracksState.tracks.getOrNull(index) ?: return false
                val subtitleId = track.externalSubtitleId(subtitleTracksState.addedSubtitleIds) ?: return false
                if (subtitleId !in subtitleTracksState.addedSubtitleIds) return false
                onSaveSubtitleClick(subtitleId)
            }

            PlayerDebugCommandBridge.ACTION_LOCK -> {
                controlsVisibilityState.showControls()
                controlsVisibilityState.lockControls()
            }

            PlayerDebugCommandBridge.ACTION_UNLOCK -> {
                controlsVisibilityState.showControls()
                controlsVisibilityState.unlockControls()
            }

            PlayerDebugCommandBridge.ACTION_TOGGLE_LOCK -> {
                controlsVisibilityState.showControls()
                if (controlsVisibilityState.isControlsLocked) controlsVisibilityState.unlockControls() else controlsVisibilityState.lockControls()
            }

            PlayerDebugCommandBridge.ACTION_CYCLE_SCALE -> {
                videoZoomAndContentScaleState.switchToNextVideoContentScale()
                controlsVisibilityState.showControls()
            }

            PlayerDebugCommandBridge.ACTION_SHOW_SCALE -> openOverlayPanel(MenuRoute.VideoContentScale)

            PlayerDebugCommandBridge.ACTION_SHOW_DECODER -> openOverlayPanel(MenuRoute.Decoder)

            PlayerDebugCommandBridge.ACTION_SHOW_VIDEO_FILTERS -> showVideoFilters()

            PlayerDebugCommandBridge.ACTION_SHOW_AUDIO_EQUALIZER -> openOverlayPanel(MenuRoute.AudioEqualizer)

            PlayerDebugCommandBridge.ACTION_PIP -> {
                enterPictureInPicture()
            }

            PlayerDebugCommandBridge.ACTION_SCREENSHOT -> onScreenshotClick()

            PlayerDebugCommandBridge.ACTION_BACKGROUND -> onPlayInBackgroundClick()

            PlayerDebugCommandBridge.ACTION_SHOW_SLEEP_TIMER -> openOverlayPanel(MenuRoute.SleepTimer)

            PlayerDebugCommandBridge.ACTION_SHOW_MARKS -> openOverlayPanel(MenuRoute.PlaybackMarks)

            PlayerDebugCommandBridge.ACTION_SHOW_CHAPTERS -> openOverlayPanel(MenuRoute.Chapters)

            PlayerDebugCommandBridge.ACTION_CHAPTER_SWIPE_NEXT -> {
                if (!switchChapter(ChapterSwipeDirection.NEXT)) return false
            }

            PlayerDebugCommandBridge.ACTION_CHAPTER_SWIPE_PREVIOUS -> {
                if (!switchChapter(ChapterSwipeDirection.PREVIOUS)) return false
            }

            PlayerDebugCommandBridge.ACTION_MARK_ADD -> {
                val didAdd = runBlocking {
                    viewModel.addPlaybackMarkNow(
                        mediaItem = player.currentMediaItem,
                        positionMs = player.currentPosition,
                        durationMs = player.duration,
                    )
                }
                if (!didAdd) return false
                controlsVisibilityState.showControls()
            }

            PlayerDebugCommandBridge.ACTION_MARK_LIST -> {
                extras?.putString(
                    "value",
                    playbackMarks.joinToString(separator = "|") { mark -> "${mark.id}@${mark.positionMs}" },
                )
            }

            PlayerDebugCommandBridge.ACTION_MARK_SEEK -> {
                val markId = markIdFrom(extras)
                val positionMs = markPositionFrom(extras)
                val mark = markId?.let { id -> playbackMarks.firstOrNull { it.id == id } }
                    ?: positionMs?.let { PlaybackMark(mediaUri = "", positionMs = it, durationMs = player.duration) }
                    ?: playbackMarks.firstOrNull()
                    ?: return false
                seekToPlaybackMark(mark)
            }

            PlayerDebugCommandBridge.ACTION_MARK_DELETE -> {
                val markId = markIdFrom(extras) ?: playbackMarks.firstOrNull()?.id ?: return false
                runBlocking { viewModel.deletePlaybackMarkNow(markId) }
            }

            PlayerDebugCommandBridge.ACTION_SHOW_MENU -> {
                controlsVisibilityState.hideControls()
                menuRouteStack = listOf(MenuRoute.Root)
            }

            PlayerDebugCommandBridge.ACTION_MENU_BACK -> {
                if (menuRouteStack.size > 1) {
                    popMenuRoute()
                } else {
                    dismissOverlay()
                }
            }

            PlayerDebugCommandBridge.ACTION_STRESS_PAN_ZOOM -> {
                stressPanZoom(extras)
            }

            PlayerDebugCommandBridge.ACTION_PANEL_RESIZE -> {
                val command = extras?.getString("value").orEmpty()
                if (!floatingPanelState.applyDebugCommand(command)) return false
                extras?.putString("value", floatingPanelState.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_PANEL_MOVE -> {
                val command = extras?.getString("value").orEmpty()
                if (!floatingPanelState.applyDebugMove(command)) return false
                extras?.putString("value", floatingPanelState.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_PANEL_STATE -> {
                extras?.putString("value", floatingPanelState.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_SHOW_CAST -> openOverlayPanel(MenuRoute.Cast)

            PlayerDebugCommandBridge.ACTION_CAST_CONNECT -> {
                val address = extras?.getString("value").orEmpty()
                val source = currentCastMediaSource() ?: return false
                val startPositionMs = mediaPresentationState.position.coerceAtLeast(0L)
                viewModel.castSessionManager.connectToManualAddress(address, source, startPositionMs)
                dismissOverlay()
                controlsVisibilityState.showControls()
                extras?.putString("value", viewModel.castSessionManager.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_CAST_DISCONNECT -> {
                disconnectCastAndResumeLocal()
                extras?.putString("value", viewModel.castSessionManager.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_CAST_STATE -> {
                extras?.putString("value", viewModel.castSessionManager.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_CAST_VOLUME -> {
                val targetVolume = extras?.getString("value")?.toIntOrNull() ?: return false
                viewModel.castSessionManager.setTvVolume(targetVolume)
                extras?.putString("value", viewModel.castSessionManager.debugSnapshot())
            }

            PlayerDebugCommandBridge.ACTION_AB_LOOP_ENABLE,
            PlayerDebugCommandBridge.ACTION_AB_LOOP_DISABLE,
            PlayerDebugCommandBridge.ACTION_AB_LOOP_SET,
            PlayerDebugCommandBridge.ACTION_AB_LOOP_STATE,
            PlayerDebugCommandBridge.ACTION_AB_LOOP_COLLAPSE,
            PlayerDebugCommandBridge.ACTION_SHOW_SMART_SKIP,
            PlayerDebugCommandBridge.ACTION_SMART_SKIP_STATE,
            PlayerDebugCommandBridge.ACTION_SMART_SKIP_SET_FOLDER,
            PlayerDebugCommandBridge.ACTION_SMART_SKIP_UNDO,
            PlayerDebugCommandBridge.ACTION_SMART_SKIP_SET_SESSION,
            -> return handleLoopAndSmartSkipDebugAction(
                action = action,
                extras = extras,
                isCastingActive = castState.isCastingActive,
                durationMs = mediaPresentationState.duration,
                positionMs = mediaPresentationState.position,
                abLoopState = abLoopState,
                smartSkipState = smartSkipState,
                onOpenSmartSkipPanel = { openOverlayPanel(MenuRoute.SmartSkip) },
                onDismissOverlay = ::dismissOverlay,
                onShowControls = { controlsVisibilityState.showControls() },
            ) ?: false

            else -> return false
        }
        return true
    }

    val currentDebugActionHandler = rememberUpdatedState(::handleDebugPlayerAction)
    DisposableEffect(Unit) {
        val token = PlayerDebugCommandBridge.setHandler { action, extras -> currentDebugActionHandler.value(action, extras) }
        onDispose { PlayerDebugCommandBridge.clearHandler(token) }
    }

    val isCenteredLayout = playerPreferences.controlsLayout.isCentered
    val isBufferingVisible = rememberPlayerBufferingVisible(
        isBuffering = mediaPresentationState.isBuffering && !castState.isRemoteControlled,
        hasRenderedFirstFrame = mediaPresentationState.hasRenderedFirstFrame,
        isNetworkSource = mediaPresentationState.isNetworkSource,
        isSeeking = seekGestureState.isSeeking || hasSeekGestureIndicator,
        isSeekInFlight = seekGestureState.pendingSeekPosition != null,
        isDebugForcedVisible = isDebugBufferingPreviewVisible,
    )
    val shouldSuppressCenterOverlay = hasSeekGestureIndicator ||
        videoZoomAndContentScaleState.isZooming ||
        videoZoomAndContentScaleState.shouldShowContentScaleIndicator
    val isCenterGestureActive = tapGestureState.seekMillis != 0L ||
        volumeAndBrightnessGestureState.activeGesture != null
    val shouldShowCenteredControls = isCenteredLayout &&
        !castState.isRemoteControlled &&
        controlsVisibilityState.isControlsVisible &&
        !controlsVisibilityState.isControlsLocked &&
        !controlsVisibilityState.isUnlockButtonVisible &&
        !shouldSuppressCenterOverlay &&
        !isCenterGestureActive
    val bufferingPresentation = if (shouldShowCenteredControls) {
        when (playerPreferences.centeredBufferingStyle) {
            CenteredBufferingStyle.OUTER_RING -> PlayerBufferingPresentation.CENTERED_OUTER_RING
            CenteredBufferingStyle.REPLACE_ICON -> PlayerBufferingPresentation.CENTERED_REPLACE_ICON
        }
    } else {
        PlayerBufferingPresentation.STANDALONE
    }

    val shouldUseFrostedBackdrop = remember(
        videoTracksState.allTracks,
        videoTracksState.mediaId,
        metadataState.title,
        mediaPresentationState.hasRenderedFirstFrame,
    ) {
        isRuntimeShaderSupported() && player.canUseFrostedBackdrop()
    }
    val playerBackdrop = if (shouldUseFrostedBackdrop) {
        rememberLayerBackdrop(backgroundColor = Color.Black)
    } else {
        null
    }
    val isFrostedBackdropActive = playerBackdrop != null &&
        (
            menuRouteStack.isNotEmpty() ||
                shouldShowCenteredControls ||
                castState.phase != CastPhase.IDLE ||
                (abLoopState.isActive && controlsVisibilityState.isControlsVisible) ||
                abLoopState.feedback != null
            )
    var backdropFrameTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(
        isFrostedBackdropActive,
        mediaPresentationState.isPlaying,
        mediaPresentationState.hasRenderedFirstFrame,
    ) {
        if (!isFrostedBackdropActive) return@LaunchedEffect
        backdropFrameTick++
        if (!mediaPresentationState.isPlaying) return@LaunchedEffect
        var lastRefreshNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (frameNanos - lastRefreshNanos >= FROSTED_BACKDROP_REFRESH_INTERVAL_NS) {
                    lastRefreshNanos = frameNanos
                    backdropFrameTick++
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalControlsVisibilityState provides controlsVisibilityState,
        LocalPlayerBackdrop provides playerBackdrop,
        LocalPlayerIndicatorAlpha provides playerPreferences.indicatorBackgroundAlpha,
        LocalPlayerInputHintsState provides inputHintsState,
    ) {
        Box(
            modifier = modifier.pointerInput(Unit) {
                // 任意触摸立即退出键盘/遥控提示态，不消费事件以保留原有手势。
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            inputHintsState.markPointerTouch()
                        }
                    }
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onSizeChanged { size ->
                        floatingPanelState.updateViewport(size.width, size.height)
                    },
            ) {
                val safeDrawingTopPadding = WindowInsets.safeDrawing
                    .asPaddingValues()
                    .calculateTopPadding()
                val gestureIndicatorTopPadding = maxOf(
                    safeDrawingTopPadding,
                    pictureInPictureState.videoViewRect
                        ?.top
                        ?.let { with(LocalDensity.current) { it.toDp() } }
                        ?: 0.dp,
                ) + 16.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (playerBackdrop != null) {
                                Modifier
                                    .layerBackdrop(playerBackdrop)
                                    .drawBehind {
                                        // 仅在磨砂浮层展示时读取帧计数，驱动实时背景图层重录。
                                        if (backdropFrameTick < 0) return@drawBehind
                                    }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    val shouldRenderAmbienceBackground = isAmbienceModeEnabled && player.canUseTextureViewForAmbience()
                    if (shouldRenderAmbienceBackground) {
                        val ambienceMediaKey = player.currentAmbienceMediaKey()
                        AmbienceBackground(
                            player = player,
                            mediaKey = ambienceMediaKey,
                            videoOutputGeneration = videoOutputGeneration,
                            decoderPriority = playerPreferences.decoderPriority,
                            shouldApplyVideoFilters = playerPreferences.shouldApplyVideoFilters,
                            videoViewRect = pictureInPictureState.videoViewRect,
                            hasRenderedFirstFrame = mediaPresentationState.hasRenderedFirstFrame,
                            isPlaying = mediaPresentationState.isPlaying,
                            isBuffering = mediaPresentationState.isBuffering,
                            isSeeking = seekGestureState.isSeeking,
                            positionMsProvider = { mediaPresentationState.position },
                            cachedFrameBitmap = viewModel.ambienceFrameFor(ambienceMediaKey)
                                ?: viewModel.latestAmbienceFrame(),
                            onFrameCaptured = viewModel::updateAmbienceFrame,
                        )
                    }

                    PlayerContentFrame(
                        player = player,
                        videoOutputGeneration = videoOutputGeneration,
                        pictureInPictureState = pictureInPictureState,
                        controlsVisibilityState = controlsVisibilityState,
                        tapGestureState = tapGestureState,
                        seekGestureState = seekGestureState,
                        videoZoomAndContentScaleState = videoZoomAndContentScaleState,
                        volumeAndBrightnessGestureState = volumeAndBrightnessGestureState,
                        subtitleConfiguration = SubtitleConfiguration(
                            shouldUseSystemCaptionStyle = activePlayerPreferences.shouldUseSystemCaptionStyle,
                            shouldShowBackground = activePlayerPreferences.shouldShowSubtitleBackground,
                            font = activePlayerPreferences.subtitleFont,
                            textSize = activePlayerPreferences.subtitleTextSize,
                            shouldUseBoldText = activePlayerPreferences.shouldUseBoldSubtitleText,
                            color = activePlayerPreferences.subtitleColor,
                            edgeStyle = activePlayerPreferences.subtitleEdgeStyle,
                            outlineThickness = activePlayerPreferences.subtitleOutlineThickness,
                            shadowStrength = activePlayerPreferences.subtitleShadowStrength,
                            bottomPaddingFraction = activePlayerPreferences.subtitleBottomPaddingFraction,
                            shouldApplyEmbeddedStyles = activePlayerPreferences.shouldApplyEmbeddedStyles,
                            subtitleScale = activePlayerPreferences.subtitleScale,
                            externalSubtitleFontSource = externalSubtitleFontSource,
                        ),
                        shouldAttachVideoOutput = shouldAttachActivityVideoOutput,
                        shouldUseTextureView = isVideoMirrored || shouldUseFrostedBackdrop,
                        isVideoMirrored = isVideoMirrored,
                        isChapterSwipeEnabled = chaptersState.chapters.size > 1,
                        onChapterSwipe = { direction -> switchChapter(direction) },
                    )

                    AnimatedVisibility(
                        visible = shouldShowControlsScrim,
                        enter = fadeIn(tween(durationMillis = 320, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(durationMillis = 280, easing = FastOutSlowInEasing)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Color.Black.copy(alpha = CONTROLS_SCRIM_ALPHA),
                                ),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = menuRouteStack.isEmpty(),
                    enter = GestureIndicatorMotion.topEnter,
                    exit = GestureIndicatorMotion.topExit,
                ) {
                    CastStageOverlay(
                        castState = castState,
                        shouldShowPlayPauseAction = playerPreferences.controlsLayout.isCentered,
                        onTogglePlayPause = viewModel.castSessionManager::togglePlayPause,
                        onVolumeDown = { viewModel.castSessionManager.stepTvVolume(-CAST_VOLUME_STEP) },
                        onVolumeUp = { viewModel.castSessionManager.stepTvVolume(CAST_VOLUME_STEP) },
                        onSwitchDevice = { openOverlayPanel(MenuRoute.Cast) },
                        onDisconnect = ::disconnectCastAndResumeLocal,
                        onRetry = {
                            currentCastMediaSource()?.let { source ->
                                viewModel.castSessionManager.retryConnection(source)
                            }
                        },
                    )
                }

                PlayerBufferingOverlay(
                    visible = isBufferingVisible,
                    presentation = bufferingPresentation,
                    modifier = Modifier.align(Alignment.Center),
                )
                DoubleTapIndicator(tapGestureState = tapGestureState)

                val activeTopIndicator: TopIndicatorState? = when {
                    activeSeekAmountMs != null -> {
                        val targetPositionMs = seekGestureState.pendingSeekPosition
                            ?: ((seekGestureState.seekStartPosition ?: 0L) + activeSeekAmountMs)
                        TopIndicatorState.Seek(
                            seekAmountMs = activeSeekAmountMs,
                            targetPositionMs = targetPositionMs,
                            durationMs = mediaPresentationState.duration.coerceAtLeast(0L),
                        )
                    }
                    speedOverlayUiState != null -> TopIndicatorState.Speed(
                        speed = speedOverlayUiState.speed,
                        speedText = speedOverlayUiState.speedText,
                    )
                    isChapterFeedbackVisible -> chapterSwitchFeedback?.let { TopIndicatorState.Chapter(it) }
                    isAbLoopFeedbackVisible -> abLoopState.feedback?.let { TopIndicatorState.AbLoop(it) }
                    else -> null
                }

                // 抢占切换时旧指示条在 70 ms 内退场以避免重影，自然消失使用 220 ms 淡出。
                AnimatedContent(
                    targetState = activeTopIndicator,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(1f)
                        .padding(top = gestureIndicatorTopPadding),
                    contentAlignment = Alignment.TopCenter,
                    contentKey = { it?.javaClass },
                    transitionSpec = {
                        val transition = when {
                            initialState == null || targetState == null -> {
                                GestureIndicatorMotion.topEnter togetherWith GestureIndicatorMotion.topExit
                            }
                            else -> {
                                GestureIndicatorMotion.topPreemptedEnter togetherWith GestureIndicatorMotion.topPreemptedExit
                            }
                        }
                        transition.using(SizeTransform(clip = false))
                    },
                    label = "top_gesture_indicator",
                ) { indicator ->
                    when (indicator) {
                        is TopIndicatorState.Seek -> SeekGestureIndicator(
                            seekAmountMs = indicator.seekAmountMs,
                            targetPositionMs = indicator.targetPositionMs,
                            durationMs = indicator.durationMs,
                        )
                        is TopIndicatorState.Speed -> LongPressSpeedOverlay(
                            modifier = Modifier.testTag("long_press_speed_overlay"),
                            speed = indicator.speed,
                            speedText = indicator.speedText,
                        )
                        is TopIndicatorState.Chapter -> ChapterSwitchIndicator(chapter = indicator.chapter)
                        is TopIndicatorState.AbLoop -> AbLoopFeedbackIndicator(feedback = indicator.feedback)
                        null -> Unit
                    }
                }

                val isLockControlInTopBar = playerPreferences.controlsArrangement
                    .slotOf(PlayerControl.LOCK) == PlayerControlSlot.TOP_RIGHT
                AnimatedVisibility(
                    visible = controlsVisibilityState.isUnlockButtonVisible,
                    enter = GestureIndicatorMotion.topEnter,
                    exit = GestureIndicatorMotion.topExit,
                    modifier = Modifier
                        .align(if (isLockControlInTopBar) Alignment.TopEnd else Alignment.BottomEnd)
                        .padding(unlockControlsButtonPadding(isLockControlInTopBar)),
                ) {
                    // 解锁按钮跟随自定义锁定控件的位置：顶栏右上角，或在底栏控件上方
                    UnlockControlsButton(
                        onClick = { controlsVisibilityState.unlockControls() },
                    )
                }
                if (!controlsVisibilityState.isUnlockButtonVisible) {
                    PlayerControlsView(
                        topView = {
                            AnimatedVisibility(
                                visible = controlsVisibilityState.isControlsVisible && !controlsVisibilityState.isControlsLocked,
                                enter = GestureIndicatorMotion.topEnter,
                                exit = GestureIndicatorMotion.topExit,
                            ) {
                                ControlsTopModernView(
                                    title = (metadataState.title ?: "").takeIf { shouldShowPlayerTitle }.orEmpty(),
                                    onBackClick = { onBackClick() },
                                    onMenuClick = {
                                        controlsVisibilityState.hideControls()
                                        menuRouteStack = listOf(MenuRoute.Root)
                                    },
                                    topRightControls = playerPreferences.playerControls(PlayerControlSlot.TOP_RIGHT),
                                    bindings = controlBindings,
                                    maxVisibleControls = cornerControlsCapacity.topRight,
                                    onOpenPanel = ::openOverlayPanel,
                                )
                            }
                        },
                        middleView = {
                            AnimatedVisibility(
                                visible = shouldShowCenteredControls,
                                enter = GestureIndicatorMotion.topEnter,
                                exit = GestureIndicatorMotion.topExit,
                            ) {
                                ControlsCenterModernView(
                                    layout = playerPreferences.controlsLayout,
                                    bufferingStyle = playerPreferences.centeredBufferingStyle,
                                    isPortrait = isPortrait,
                                    isPlaying = mediaPresentationState.isPlaying,
                                    isBuffering = isBufferingVisible,
                                    hasPrevious = player.hasPreviousMediaItem(),
                                    hasNext = player.hasNextMediaItem(),
                                    shouldHideSingleVideoSkipControls = playerPreferences.shouldHideSingleVideoSkipControls,
                                    onPlayPauseClick = {
                                        if (player.isPlaying) player.pause() else player.play()
                                        controlsVisibilityState.showControls()
                                    },
                                    onPreviousClick = {
                                        player.seekToPrevious()
                                        controlsVisibilityState.showControls()
                                    },
                                    onNextClick = {
                                        player.seekToNext()
                                        controlsVisibilityState.showControls()
                                    },
                                )
                            }
                            val activeInfoText = when {
                                videoZoomAndContentScaleState.isZooming -> "${(videoZoomAndContentScaleState.zoom * 100).toInt()}%"
                                videoZoomAndContentScaleState.shouldShowContentScaleIndicator -> stringResource(videoZoomAndContentScaleState.videoContentScale.nameRes())
                                keyboardFeedbackMessage != null -> keyboardFeedbackMessage.orEmpty()
                                else -> null
                            }
                            var lastInfoText by remember { mutableStateOf<String?>(null) }
                            if (activeInfoText != null) {
                                lastInfoText = activeInfoText
                            }
                            AnimatedVisibility(
                                visible = activeInfoText != null,
                                enter = GestureIndicatorMotion.topEnter,
                                exit = GestureIndicatorMotion.topExit,
                                modifier = Modifier.padding(top = if (isBufferingVisible && !shouldShowCenteredControls) 84.dp else 0.dp),
                            ) {
                                lastInfoText?.let { info ->
                                    InfoView(info = info)
                                }
                            }
                        },
                        bottomView = {
                            AnimatedVisibility(
                                visible = controlsVisibilityState.isControlsVisible && !controlsVisibilityState.isControlsLocked,
                                enter = GestureIndicatorMotion.topEnter,
                                exit = GestureIndicatorMotion.topExit,
                            ) {
                                val isCasting = castState.isCastingActive
                                val isDisplayedPlaying = if (isCasting) {
                                    castState.transportState == CastTransportState.PLAYING
                                } else {
                                    mediaPresentationState.isPlaying
                                }
                                ControlsBottomModernView(
                                    mediaPresentationState = mediaPresentationState,
                                    pendingSeekPosition = if (isCasting) pendingCastSeekPosition else seekGestureState.pendingSeekPosition,
                                    isPlaying = isDisplayedPlaying,
                                    hasPrevious = player.hasPreviousMediaItem(),
                                    hasNext = player.hasNextMediaItem(),
                                    onPlayPauseClick = {
                                        if (isCasting) {
                                            viewModel.castSessionManager.togglePlayPause()
                                        } else if (player.isPlaying) {
                                            player.pause()
                                        } else {
                                            player.play()
                                        }
                                    },
                                    onPreviousClick = { player.seekToPrevious() },
                                    onNextClick = { player.seekToNext() },
                                    bottomRightControls = playerPreferences.playerControls(PlayerControlSlot.BOTTOM_RIGHT),
                                    bindings = controlBindings,
                                    maxVisibleControls = cornerControlsCapacity.bottomRight,
                                    onOpenPanel = ::openOverlayPanel,
                                    onSeek = { positionMs ->
                                        if (isCasting) {
                                            pendingCastSeekPosition = positionMs
                                        } else {
                                            seekGestureState.onSeek(positionMs)
                                        }
                                    },
                                    onSeekEnd = {
                                        if (isCasting) {
                                            pendingCastSeekPosition?.let { targetMs ->
                                                viewModel.castSessionManager.seekTo(targetMs)
                                            }
                                            pendingCastSeekPosition = null
                                        } else {
                                            seekGestureState.pendingSeekPosition?.let(smartSkipState::onManualSeekCommitted)
                                            seekGestureState.onSeekEnd()
                                        }
                                    },
                                    controlsLayout = playerPreferences.controlsLayout,
                                    centeredBottomTimeStyle = playerPreferences.centeredBottomTimeStyle,
                                    isPortrait = isPortrait,
                                    abLoopState = abLoopState,
                                    smartSkipIntro = if (smartSkipState.isEnabled && !isCasting) smartSkipState.resolvedIntro else null,
                                    smartSkipOutro = if (smartSkipState.isEnabled && !isCasting) smartSkipState.resolvedOutro else null,
                                    positionOverrideMs = castState.positionMs.takeIf { isCasting },
                                    durationOverrideMs = castState.durationMs.takeIf { isCasting && it > 0L },
                                    seekStepMs = playerPreferences.seekIncrement.seconds.inWholeMilliseconds,
                                    onOpenShortcutsOverlay = { isShortcutsOverlayVisible = true },
                                )
                            }
                        },
                    )
                }

                VolumeBrightnessOverlay(
                    style = playerPreferences.volumeBrightnessBarStyle,
                    activeGesture = volumeAndBrightnessGestureState.activeGesture
                        .takeUnless { shouldHideVolumeBrightnessOverlay },
                    isDragging = volumeAndBrightnessGestureState.isDragging,
                    volumePercentage = volumeState.volumePercentage,
                    maxVolumePercentage = volumeState.maxVolumePercentage,
                    brightnessPercentage = brightnessState.brightnessPercentage,
                    onDirectDragStart = volumeAndBrightnessGestureState::onDirectDragStart,
                    onDirectValueChange = volumeAndBrightnessGestureState::onDirectValueChange,
                    onDirectDragEnd = volumeAndBrightnessGestureState::onDirectDragEnd,
                )

                SmartSkipUndoOverlayHost(
                    smartSkipState = smartSkipState,
                    isControlsVisible = controlsVisibilityState.isControlsVisible,
                    isControlsLocked = controlsVisibilityState.isControlsLocked,
                    isMenuVisible = isMenuPanelVisible,
                    isPortrait = isPortrait,
                )
            }

            val currentRoute = menuRouteStack.lastOrNull()
            val canGoBack = menuRouteStack.size > 1
            // HDR 与杜比视界无实时模糊时，在非画面预览类菜单后叠一层柔和压暗，减轻高亮 HDR 视频反光干扰。
            val shouldShowNonBlurMenuScrim = !shouldUseFrostedBackdrop &&
                currentRoute != null &&
                !isSubtitlePreviewing &&
                currentRoute != MenuRoute.Root &&
                currentRoute != MenuRoute.VideoFilters &&
                currentRoute !is MenuRoute.SubtitlePreferences
            AnimatedVisibility(
                visible = shouldShowNonBlurMenuScrim,
                enter = GestureIndicatorMotion.topEnter,
                exit = GestureIndicatorMotion.topExit,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = NON_BLUR_MENU_SCRIM_ALPHA)),
                )
            }
            if (currentRoute != null && !isSubtitlePreviewing) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .noRippleClickable { dismissOverlay() },
                )
            }
            val menuPanelTokens = rememberPlayerPanelTokens()
            val activeSizeTier = currentRoute.panelSizeTier(
                isAudioEqualizerAdvancedExpanded = isAudioEqualizerAdvancedExpanded,
                hasOnlineSubtitleResults = onlineSubtitleSearch.results.isNotEmpty(),
            )
            MenuOverlayView(
                externalRoute = currentRoute.takeUnless { isSubtitlePreviewing },
                title = { route -> route.panelTitle(playlistItemCount = playlistState.playlist.size) },
                canGoBack = canGoBack,
                sizeTier = activeSizeTier,
                panelState = floatingPanelState,
                onBack = {
                    if (canGoBack) popMenuRoute() else dismissOverlay()
                },
                onDismiss = ::dismissOverlay,
                miniIslandActions = if (currentRoute == MenuRoute.Root) {
                    {
                        MiniIslandTwinActions(
                            onExpandAll = { navigateToMenuRoute(MenuRoute.AllMenu) },
                            onDismiss = ::dismissOverlay,
                        )
                    }
                } else {
                    null
                },
                trailingActions = { route ->
                    when (route) {
                        is MenuRoute.SubtitlePreferences -> if (route.page.isStylePage) {
                            MiuixIconButton(
                                modifier = Modifier.testTag("btn_subtitle_preview_screen"),
                                onClick = {
                                    controlsVisibilityState.hideControls()
                                    isSubtitlePreviewing = true
                                },
                            ) {
                                MiuixIcon(AppIcons.Focus, contentDescription = stringResource(coreUiR.string.subtitle_preview_screen), tint = menuPanelTokens.contentColor)
                            }
                        }
                        MenuRoute.SubtitleSearch -> {
                            MiuixIconButton(
                                modifier = Modifier.testTag("btn_online_subtitle_settings"),
                                onClick = { navigateToMenuRoute(MenuRoute.SubtitleSearchSettings) },
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.Settings,
                                    contentDescription = stringResource(coreUiR.string.online_subtitle_search_settings),
                                    tint = menuPanelTokens.contentColor,
                                )
                            }
                        }
                        MenuRoute.VideoFilters -> {
                            MiuixIconButton(
                                modifier = Modifier.testTag("btn_save_video_filter_preset"),
                                onClick = { isSaveFilterPresetDialogVisible = true },
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.Save,
                                    contentDescription = stringResource(coreUiR.string.save_video_filter_preset),
                                    tint = menuPanelTokens.contentColor,
                                )
                            }
                            MiuixIconButton(
                                modifier = Modifier.testTag("btn_video_filter_presets"),
                                onClick = { navigateToMenuRoute(MenuRoute.VideoFilterPresets) },
                            ) {
                                MiuixIcon(
                                    imageVector = AppIcons.ColorFilter,
                                    contentDescription = stringResource(coreUiR.string.video_filter_presets),
                                    tint = menuPanelTokens.contentColor,
                                )
                            }
                        }
                        else -> Unit
                    }
                },
            ) { route ->
                menuContentState.SaveableStateProvider(route.toString()) {
                    when (route) {
                        MenuRoute.Root -> MenuMiniIslandContent(
                            menuControls = playerPreferences.playerControls(PlayerControlSlot.MENU),
                            bindings = controlBindings,
                            onNavigate = ::navigateToMenuRoute,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.AllMenu -> MenuRootContent(
                            menuControls = playerPreferences.playerControls(PlayerControlSlot.MENU),
                            bindings = controlBindings,
                            onNavigate = ::navigateToMenuRoute,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.Mute -> ToggleOptionSelectorContent(
                            panelTestTag = "panel_mute_switch",
                            isEnabled = if (castState.isCastingActive) castState.isTvMuted else volumeState.isMuted,
                            offTestTag = "btn_mute_off",
                            onTestTag = "btn_mute_on",
                            onEnabledChanged = ::setMuted,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.AmbienceMode -> ToggleOptionSelectorContent(
                            panelTestTag = "panel_ambience_mode",
                            isEnabled = isAmbienceModeEnabled,
                            offTestTag = "btn_ambience_mode_off",
                            onTestTag = "btn_ambience_mode_on",
                            onEnabledChanged = { isEnabled ->
                                setAmbienceModeEnabled(
                                    isEnabled = isEnabled,
                                    shouldShowControls = false,
                                )
                            },
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.MirrorVideo -> ToggleOptionSelectorContent(
                            panelTestTag = "panel_mirror_video",
                            isEnabled = isVideoMirrored,
                            offTestTag = "btn_mirror_video_off",
                            onTestTag = "btn_mirror_video_on",
                            onEnabledChanged = ::setVideoMirrored,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.Audio -> AudioTrackSelectorContent(
                            player = player,
                            onSelectAudioTrackClick = onSelectAudioTrackClick,
                            onRemoveAudioTrackClick = onRemoveAudioTrackClick,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.Subtitle -> SubtitleSelectorContent(
                            player = player,
                            subtitleTracksState = subtitleTracksState,
                            onShowAddSubtitle = { navigateToMenuRoute(MenuRoute.SubtitleAdd) },
                            onShowSync = { navigateToMenuRoute(MenuRoute.SubtitleSync) },
                            onShowDirectory = { navigateToMenuRoute(MenuRoute.SubtitlePreferences(SubtitleSettingsPage.DIRECTORY)) },
                            onShowLoadingSettings = { navigateToMenuRoute(MenuRoute.SubtitlePreferences(SubtitleSettingsPage.LOADING)) },
                            onShowSubtitleDetails = { subtitleKey ->
                                subtitleTracksState.mediaId?.let { mediaId ->
                                    navigateToMenuRoute(MenuRoute.SubtitleDetails(mediaId, subtitleKey))
                                }
                            },
                            preferences = activePlayerPreferences,
                            canUndoRemoval = subtitlePanelState.removedSubtitle?.mediaId == subtitleTracksState.mediaId && subtitlePanelState.removedSubtitle != null,
                            onUndoRemoval = onUndoSubtitleRemoval,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.SubtitleAdd -> AddSubtitleContent(
                            onSelectSubtitleClick = onSelectSubtitleClick,
                            onAddOnlineSubtitleClick = onAddOnlineSubtitleClick,
                            onShowSubtitleSearch = { navigateToMenuRoute(MenuRoute.SubtitleSearch) },
                            onDismiss = ::dismissOverlay,
                        )
                        MenuRoute.SubtitleSync -> SubtitleSyncContent(player, subtitleTracksState, ::popMenuRoute)
                        is MenuRoute.SubtitlePreferences, MenuRoute.SubtitleSearchSettings -> SubtitlePreferencesPanel(
                            page = (route as? MenuRoute.SubtitlePreferences)?.page ?: SubtitleSettingsPage.SEARCH,
                            player = player,
                            tracks = subtitleTracksState,
                            preferences = activePlayerPreferences,
                            fonts = subtitleFontLibrary,
                            fontSource = externalSubtitleFontSource,
                            state = subtitlePanelState,
                            panelViewModel = subtitlePanelViewModel,
                            playerViewModel = viewModel,
                            onStyleChange = ::updateSubtitleStyle,
                            onNavigate = { navigateToMenuRoute(MenuRoute.SubtitlePreferences(it)) },
                            onBack = ::popMenuRoute,
                            onImportFonts = onImportSubtitleFonts,
                            onImportFontDirectory = onImportSubtitleFontDirectory,
                            onSelectDirectory = onSelectSubtitleDirectory,
                        )

                        is MenuRoute.SubtitleDetails -> SubtitleDetailsContent(
                            target = route,
                            tracksState = subtitleTracksState,
                            externalSubtitleIds = player.externalSubtitleIds(),
                            onSaveSubtitleClick = onSaveSubtitleClick,
                            onSaveToLibrary = onSaveSubtitleToLibrary,
                            isSaving = subtitlePanelState.isBusy,
                            onRemoveSubtitleClick = onRemoveSubtitleClick,
                            onUnavailable = {
                                if (menuRouteStack.lastOrNull() == route) popMenuRoute()
                            },
                        )

                        MenuRoute.SubtitleSearch -> OnlineSubtitleSearchContent(
                            state = onlineSubtitleSearch,
                            onQueryChange = viewModel::onOnlineSubtitleQueryChange,
                            onSearch = viewModel::onSearchOnlineSubtitles,
                            onSelectResult = viewModel::onDownloadOnlineSubtitle,
                            onCancelDownload = viewModel::onCancelOnlineSubtitleDownload,
                            onShowSubtitleTracks = { navigateToMenuRoute(MenuRoute.Subtitle) },
                        )

                        MenuRoute.SubtitleSearchLanguage -> OnlineSubtitleLanguageContent(
                            selected = onlineSubtitleSearch.preferences.languageFilter,
                            onSelect = {
                                viewModel.onOnlineSubtitleLanguageFilterChange(it)
                                popMenuRoute()
                            },
                        )

                        MenuRoute.PlaybackSpeed -> PlaybackSpeedSelectorContent(player = player)

                        MenuRoute.VideoContentScale -> VideoContentScaleSelectorContent(
                            videoContentScale = videoZoomAndContentScaleState.videoContentScale,
                            isCustomZoomActive = !videoZoomAndContentScaleState.zoom.isDefaultVideoZoom(),
                            onVideoContentScaleChanged = {
                                videoZoomAndContentScaleState.onVideoContentScaleChanged(it)
                            },
                            onShowVideoFilters = null,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.VideoFilters -> VideoFiltersPanel(
                            modifier = Modifier.fillMaxSize(),
                            preferences = playerPreferences,
                            onPreferencesChange = ::updateVideoFilters,
                        )
                        MenuRoute.VideoFilterPresets -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp, bottom = 16.dp),
                        ) {
                            VideoFilterPresetListContent(
                                preferences = playerPreferences,
                                onApplyBuiltInPreset = { preset ->
                                    viewModel.applyVideoFilterBuiltInPreset(preset)
                                    popMenuRoute()
                                },
                                onApplyPreset = { preset ->
                                    viewModel.applyVideoFilterPreset(preset)
                                    popMenuRoute()
                                },
                                onDeletePreset = viewModel::deleteVideoFilterPreset,
                            )
                        }

                        MenuRoute.AudioEqualizer -> AudioEqualizerPanel(
                            modifier = Modifier.fillMaxSize(),
                            preferences = playerPreferences,
                            onEnabledChange = viewModel::setAudioEqualizerEnabled,
                            onBandLevelChange = viewModel::updateAudioEqualizerBand,
                            onShowPresets = { navigateToMenuRoute(MenuRoute.AudioEqualizerPresets) },
                            onSavePreset = { isSaveEqualizerPresetDialogVisible = true },
                            onAdvancedExpandedChange = { isAudioEqualizerAdvancedExpanded = it },
                        )
                        MenuRoute.AudioEqualizerPresets -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp, bottom = 16.dp),
                        ) {
                            AudioEqualizerPresetListContent(
                                preferences = playerPreferences,
                                onApplyBuiltInPreset = { preset ->
                                    viewModel.applyAudioEqualizerBuiltInPreset(preset)
                                    popMenuRoute()
                                },
                                onApplyPreset = { preset ->
                                    viewModel.applyAudioEqualizerPreset(preset)
                                    popMenuRoute()
                                },
                                onDeletePreset = viewModel::deleteAudioEqualizerPreset,
                            )
                        }

                        MenuRoute.VideoInfo -> VideoInfoContent(
                            player = player,
                            video = currentVideoInfo,
                            durationMs = mediaPresentationState.duration,
                        )

                        MenuRoute.Playlist -> PlaylistContent(
                            isVisible = true,
                            player = player,
                        )

                        MenuRoute.SleepTimer -> SleepTimerSelectorContent(
                            sleepTimerState = sleepTimerState,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.Decoder -> DecoderPrioritySelectorContent(
                            currentDecoderPriority = playerPreferences.decoderPriority,
                            onDecoderPriorityClick = {
                                viewModel.updateDecoderPriority(it)
                                dismissOverlay()
                            },
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.PlaybackMarks -> PlaybackMarksContent(
                            modifier = Modifier.testTag("panel_playback_marks"),
                            marks = playbackMarks,
                            onAddMarkClick = ::addPlaybackMark,
                            onMarkClick = ::seekToPlaybackMark,
                            onDeleteMarkClick = { mark -> viewModel.deletePlaybackMark(mark.id) },
                        )

                        MenuRoute.Chapters -> ChaptersContent(
                            modifier = Modifier.testTag("panel_chapters"),
                            isVisible = true,
                            chapters = chaptersState.chapters,
                            positionMs = mediaPresentationState.position,
                            mediaUri = chaptersState.mediaUri,
                            onChapterClick = ::seekToChapter,
                        )

                        MenuRoute.SmartSkip -> SmartSkipPanelContent(
                            state = smartSkipState,
                            currentPositionMs = mediaPresentationState.position,
                            durationMs = mediaPresentationState.duration,
                        )

                        MenuRoute.LoopMode -> LoopModeSelectorContent(
                            player = player,
                            onDismiss = ::dismissOverlay,
                            isAbLoopActive = abLoopState.isActive,
                            onOpenAbLoop = if (castState.isCastingActive) null else ::openAbLoop,
                        )

                        MenuRoute.ShuffleMode -> ShuffleModeSelectorContent(
                            player = player,
                            onDismiss = ::dismissOverlay,
                        )

                        MenuRoute.Cast -> CastPanelContent(
                            castState = castState,
                            onStartDiscovery = viewModel.castSessionManager::startDiscovery,
                            onStopDiscovery = viewModel.castSessionManager::stopDiscovery,
                            onSelectDevice = { device ->
                                currentCastMediaSource()?.let { source ->
                                    val startPositionMs = mediaPresentationState.position.coerceAtLeast(0L)
                                    viewModel.castSessionManager.connectToDevice(device, source, startPositionMs)
                                    dismissOverlay()
                                    controlsVisibilityState.showControls()
                                }
                            },
                            onManualConnect = { address ->
                                currentCastMediaSource()?.let { source ->
                                    val startPositionMs = mediaPresentationState.position.coerceAtLeast(0L)
                                    viewModel.castSessionManager.connectToManualAddress(address, source, startPositionMs)
                                }
                            },
                            onDisconnect = {
                                disconnectCastAndResumeLocal()
                                dismissOverlay()
                            },
                        )
                    }
                }
            }
            if (isSubtitlePreviewing) {
                MiuixTextButton(
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).testTag("btn_return_subtitle_style"),
                    text = stringResource(coreUiR.string.subtitle_return_to_style),
                    onClick = { isSubtitlePreviewing = false },
                )
            }
            AnimatedVisibility(
                visible = isShortcutsOverlayVisible,
                enter = GestureIndicatorMotion.topEnter,
                exit = GestureIndicatorMotion.topExit,
            ) {
                KeyboardShortcutsOverlay(
                    onDismiss = { isShortcutsOverlayVisible = false },
                )
            }
        }
    }

    errorState.error?.let { error ->
        // 队列存在下一项时展示播放下一个按钮，单项时仅保留退出按钮
        val hasNextMediaItem = player.hasNextMediaItem()
        AppDialog(
            onDismissRequest = { },
            title = stringResource(coreUiR.string.error_playing_video),
            content = {
                MiuixText(text = stringResource(error.toMessageResId()))
            },
            confirmButton = if (hasNextMediaItem) {
                {
                    MiuixTextButton(
                        modifier = Modifier.testTag("btn_error_play_next"),
                        text = stringResource(coreUiR.string.play_next),
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        onClick = {
                            errorState.dismiss()
                            player.seekToNext()
                            player.play()
                        },
                    )
                }
            } else {
                null
            },
            dismissButton = {
                MiuixTextButton(
                    modifier = Modifier.testTag("btn_error_exit"),
                    text = stringResource(coreUiR.string.exit),
                    onClick = {
                        errorState.dismiss()
                        onBackClick()
                    },
                )
            },
        )
    }

    if (isSaveEqualizerPresetDialogVisible) {
        SavePresetNameDialog(
            title = stringResource(coreUiR.string.save_current_as_audio_equalizer_preset),
            presetNameLabel = stringResource(coreUiR.string.audio_equalizer_preset_name),
            dialogTestTag = "dialog_save_audio_equalizer_preset",
            inputTestTag = "input_equalizer_preset_name",
            confirmTestTag = "btn_save_equalizer_preset",
            onDismissRequest = { isSaveEqualizerPresetDialogVisible = false },
            onSavePreset = { name ->
                isSaveEqualizerPresetDialogVisible = false
                viewModel.saveAudioEqualizerPreset(name)
            },
            shouldKeepSystemBarsHidden = true,
        )
    }

    if (isSaveFilterPresetDialogVisible) {
        SavePresetNameDialog(
            title = stringResource(coreUiR.string.save_current_as_video_filter_preset),
            presetNameLabel = stringResource(coreUiR.string.video_filter_preset_name),
            dialogTestTag = "dialog_save_video_filter_preset",
            inputTestTag = "input_filter_preset_name",
            confirmTestTag = "btn_save_filter_preset",
            onDismissRequest = { isSaveFilterPresetDialogVisible = false },
            onSavePreset = { name ->
                isSaveFilterPresetDialogVisible = false
                viewModel.saveVideoFilterPreset(name)
            },
            shouldKeepSystemBarsHidden = true,
        )
    }

    BackHandler {
        when {
            isShortcutsOverlayVisible -> isShortcutsOverlayVisible = false
            isSubtitlePreviewing -> isSubtitlePreviewing = false
            menuRouteStack.size > 1 -> popMenuRoute()
            menuRouteStack.isNotEmpty() -> dismissOverlay()
            isTv && controlsVisibilityState.isControlsVisible && !controlsVisibilityState.isControlsLocked ->
                controlsVisibilityState.hideControls()
            else -> onBackClick()
        }
    }
}

private fun isRemoteOrKeyboardNavKey(keyCode: Int): Boolean = keyCode in setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_TAB,
    KeyEvent.KEYCODE_SPACE,
    KeyEvent.KEYCODE_MENU,
    KeyEvent.KEYCODE_INFO,
    KeyEvent.KEYCODE_H,
    KeyEvent.KEYCODE_F1,
    KeyEvent.KEYCODE_SLASH,
    KeyEvent.KEYCODE_M,
    KeyEvent.KEYCODE_C,
    KeyEvent.KEYCODE_A,
    KeyEvent.KEYCODE_N,
    KeyEvent.KEYCODE_P,
    KeyEvent.KEYCODE_L,
    KeyEvent.KEYCODE_K,
    KeyEvent.KEYCODE_J,
    KeyEvent.KEYCODE_MEDIA_PLAY,
    KeyEvent.KEYCODE_MEDIA_PAUSE,
    KeyEvent.KEYCODE_MEDIA_STOP,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    KeyEvent.KEYCODE_MEDIA_NEXT,
    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
    KeyEvent.KEYCODE_MEDIA_REWIND,
    KeyEvent.KEYCODE_CAPTIONS,
)

private fun PlayerPreferences.hasSameSubtitleStyle(other: PlayerPreferences): Boolean = subtitleFont == other.subtitleFont &&
    shouldUseSystemCaptionStyle == other.shouldUseSystemCaptionStyle &&
    shouldApplyEmbeddedStyles == other.shouldApplyEmbeddedStyles &&
    shouldUseBoldSubtitleText == other.shouldUseBoldSubtitleText &&
    subtitleTextSize == other.subtitleTextSize &&
    shouldShowSubtitleBackground == other.shouldShowSubtitleBackground &&
    subtitleColor == other.subtitleColor &&
    subtitleEdgeStyle == other.subtitleEdgeStyle &&
    subtitleOutlineThickness == other.subtitleOutlineThickness &&
    subtitleShadowStrength == other.subtitleShadowStrength &&
    subtitleBottomPaddingFraction == other.subtitleBottomPaddingFraction &&
    subtitleScale == other.subtitleScale

private fun Float.isDefaultVideoZoom(): Boolean = kotlin.math.abs(this - 1f) < 0.0001f

// 顶栏时与顶栏控件对齐；其余情况落在底栏控件行上方，水平与底栏控件对齐
@Composable
private fun unlockControlsButtonPadding(isLockControlInTopBar: Boolean): PaddingValues {
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val endPadding = systemBarsPadding.calculateEndPadding(LocalLayoutDirection.current) +
        if (isLockControlInTopBar) 4.dp else 8.dp
    return if (isLockControlInTopBar) {
        PaddingValues(
            top = systemBarsPadding.calculateTopPadding() + 4.dp,
            end = endPadding,
        )
    } else {
        PaddingValues(
            bottom = systemBarsPadding.calculateBottomPadding() + 48.dp,
            end = endPadding,
        )
    }
}

@Composable
fun InfoView(
    modifier: Modifier = Modifier,
    info: String,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    ),
) {
    val tokens = rememberPlayerPanelTokens()
    Box(
        modifier = modifier
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = info,
            style = textStyle,
            color = tokens.contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}
