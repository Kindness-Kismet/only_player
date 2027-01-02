package one.only.player.feature.player.ui.controls

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.CenteredBottomTimeStyle
import one.only.player.core.model.PlayerControl
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.model.SmartSkipSegment
import one.only.player.core.model.isCentered
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.extensions.formatAbLoopDurationShort
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.extensions.noRippleClickable
import one.only.player.feature.player.state.AbLoopEndpoint
import one.only.player.feature.player.state.AbLoopState
import one.only.player.feature.player.state.MediaPresentationState
import one.only.player.feature.player.state.durationFormatted
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.PlayerControlBinding
import one.only.player.feature.player.ui.resolve
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ControlsBottomModernView(
    modifier: Modifier = Modifier,
    mediaPresentationState: MediaPresentationState,
    pendingSeekPosition: Long?,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    bottomRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
    onSeek: (Long) -> Unit,
    onSeekEnd: () -> Unit,
    controlsLayout: PlayerControlsLayout = PlayerControlsLayout.CLASSIC,
    centeredBottomTimeStyle: CenteredBottomTimeStyle = CenteredBottomTimeStyle.STACKED,
    isPortrait: Boolean = false,
    abLoopState: AbLoopState? = null,
    smartSkipIntro: SmartSkipSegment? = null,
    smartSkipOutro: SmartSkipSegment? = null,
    positionOverrideMs: Long? = null,
    durationOverrideMs: Long? = null,
    seekStepMs: Long = 10_000L,
    onOpenShortcutsOverlay: (() -> Unit)? = null,
) {
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val controlsVisibilityState = LocalControlsVisibilityState.current
    val effectiveDuration = (durationOverrideMs ?: mediaPresentationState.duration).coerceAtLeast(0L)
    val durationText = if (durationOverrideMs != null) {
        effectiveDuration.milliseconds.formatted()
    } else {
        mediaPresentationState.durationFormatted
    }
    val displayedPosition = pendingSeekPosition ?: positionOverrideMs ?: mediaPresentationState.position
    val displayedPendingPosition = (effectiveDuration - displayedPosition).coerceAtLeast(0L)
    var shouldShowPendingPosition by rememberSaveable { mutableStateOf(false) }
    val positionText = when (shouldShowPendingPosition) {
        true -> "-${displayedPendingPosition.milliseconds.formatted()}"
        false -> displayedPosition.milliseconds.formatted()
    }
    val bufferedPosition = if (positionOverrideMs == null && mediaPresentationState.isNetworkSource && pendingSeekPosition == null) {
        mediaPresentationState.bufferedPosition.toFloat()
    } else {
        null
    }
    val handleSeek: (Float) -> Unit = {
        controlsVisibilityState?.showControls()
        onSeek(it.toLong())
    }
    val toggleRemainingTime: () -> Unit = {
        shouldShowPendingPosition = !shouldShowPendingPosition
    }

    val showAbLoop = abLoopState?.isActive == true && positionOverrideMs == null && effectiveDuration > 0L
    val activeAbLoopState = abLoopState.takeIf { showAbLoop }
    val keepControlsVisible: () -> Unit = { controlsVisibilityState?.showControls() }
    val inputHintsState = LocalPlayerInputHintsState.current

    Column(
        modifier = modifier
            .padding(systemBarsPadding)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (inputHintsState?.isKeyboardOrRemoteMode == true && onOpenShortcutsOverlay != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                PlayerKeyboardHintBar(
                    hintsState = inputHintsState,
                    onOpenShortcutsOverlay = onOpenShortcutsOverlay,
                )
            }
        }
        if (activeAbLoopState != null) {
            AbLoopControlDock(
                modifier = Modifier.padding(bottom = 4.dp),
                state = activeAbLoopState,
                durationMs = effectiveDuration,
                isPortrait = isPortrait,
                onInteraction = keepControlsVisible,
            )
        }

        val isSeekbarSidesMode = controlsLayout.isCentered &&
            centeredBottomTimeStyle == CenteredBottomTimeStyle.SEEKBAR_SIDES
        if (isSeekbarSidesMode) {
            SeekbarWithSideTimes(
                position = displayedPosition.toFloat(),
                bufferedPosition = bufferedPosition,
                duration = effectiveDuration.toFloat(),
                seekStepMs = seekStepMs,
                positionText = positionText,
                durationText = durationText,
                abLoopState = activeAbLoopState,
                smartSkipIntro = smartSkipIntro,
                smartSkipOutro = smartSkipOutro,
                onKeepControlsVisible = keepControlsVisible,
                onToggleRemainingTime = toggleRemainingTime,
                onSeek = handleSeek,
                onSeekFinished = onSeekEnd,
            )
            val resolvedBottomControls = bindings.resolve(bottomRightControls)
            if (resolvedBottomControls.isNotEmpty() || activeAbLoopState != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeAbLoopState != null) {
                        AbLoopBottomBadge(durationMs = activeAbLoopState.segmentDurationMs)
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (resolvedBottomControls.isNotEmpty()) {
                        PlayerCornerControls(
                            controls = bottomRightControls,
                            bindings = bindings,
                            maxVisibleControls = maxVisibleControls,
                            onOpenPanel = onOpenPanel,
                        )
                    }
                }
            }
            return@Column
        }

        ModernSeekbar(
            modifier = Modifier.padding(
                playerProgressHorizontalPadding(
                    containerHorizontalPadding = 8.dp,
                    trackEdgeInset = 7.dp,
                ),
            ),
            position = displayedPosition.toFloat(),
            bufferedPosition = bufferedPosition,
            duration = effectiveDuration.toFloat(),
            seekStepMs = seekStepMs,
            abLoopState = activeAbLoopState,
            smartSkipIntro = smartSkipIntro,
            smartSkipOutro = smartSkipOutro,
            onKeepControlsVisible = keepControlsVisible,
            onSeek = handleSeek,
            onSeekFinished = onSeekEnd,
        )

        if (controlsLayout.isCentered) {
            CenteredBottomActionRow(
                timeStyle = centeredBottomTimeStyle,
                positionText = positionText,
                durationText = durationText,
                abLoopDurationMs = activeAbLoopState?.segmentDurationMs,
                onToggleRemainingTime = toggleRemainingTime,
                bottomRightControls = bottomRightControls,
                bindings = bindings,
                maxVisibleControls = maxVisibleControls,
                onOpenPanel = onOpenPanel,
            )
        } else {
            ClassicBottomActionRow(
                isPlaying = isPlaying,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                positionText = positionText,
                durationText = durationText,
                abLoopDurationMs = activeAbLoopState?.segmentDurationMs,
                onPlayPauseClick = onPlayPauseClick,
                onPreviousClick = onPreviousClick,
                onNextClick = onNextClick,
                onToggleRemainingTime = toggleRemainingTime,
                bottomRightControls = bottomRightControls,
                bindings = bindings,
                maxVisibleControls = maxVisibleControls,
                onOpenPanel = onOpenPanel,
            )
        }
    }
}

@Composable
private fun ClassicBottomActionRow(
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    positionText: String,
    durationText: String,
    abLoopDurationMs: Long?,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    bottomRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    val hintsState = LocalPlayerInputHintsState.current
    val playPauseLabel = stringResource(R.string.player_controls_play_pause)
    val previousLabel = stringResource(R.string.player_controls_previous)
    val nextLabel = stringResource(R.string.player_controls_next)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalIndication provides NoOpIndication) {
            MiuixIconButton(
                modifier = Modifier
                    .then(
                        if (hintsState != null) {
                            Modifier.focusRequester(hintsState.primaryPlayFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .playerFocusableControl(
                        label = playPauseLabel,
                        shortcutKey = "Space",
                    )
                    .testTag("btn_play_pause_modern"),
                onClick = onPlayPauseClick,
            ) {
                Crossfade(
                    targetState = isPlaying,
                    animationSpec = tween(durationMillis = 120),
                    label = "play_pause_icon",
                ) { playing ->
                    MiuixIcon(
                        modifier = Modifier.size(28.dp),
                        imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
                        contentDescription = playPauseLabel,
                        tint = Color.White,
                    )
                }
            }
        }
        StackedTimeDisplay(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .noRippleClickable(onClick = onToggleRemainingTime),
            positionText = positionText,
            durationText = durationText,
        )
        MiuixIconButton(
            modifier = Modifier
                .playerFocusableControl(
                    label = previousLabel,
                    shortcutKey = "P",
                )
                .testTag("btn_previous_modern"),
            onClick = onPreviousClick,
            enabled = hasPrevious,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.SkipPrevious,
                contentDescription = previousLabel,
                tint = if (hasPrevious) Color.White else Color.White.copy(alpha = 0.4f),
            )
        }
        MiuixIconButton(
            modifier = Modifier
                .playerFocusableControl(
                    label = nextLabel,
                    shortcutKey = "N",
                )
                .testTag("btn_next_modern"),
            onClick = onNextClick,
            enabled = hasNext,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.SkipNext,
                contentDescription = nextLabel,
                tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.4f),
            )
        }
        if (abLoopDurationMs != null) {
            AbLoopBottomBadge(
                modifier = Modifier.padding(start = 4.dp),
                durationMs = abLoopDurationMs,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        PlayerCornerControls(
            controls = bottomRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            onOpenPanel = onOpenPanel,
        )
    }
}

@Composable
private fun CenteredBottomActionRow(
    timeStyle: CenteredBottomTimeStyle,
    positionText: String,
    durationText: String,
    abLoopDurationMs: Long?,
    onToggleRemainingTime: () -> Unit,
    bottomRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧时间区吸收剩余宽度，大字号或长视频时长下右下角按钮仍留在屏内。
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
                .padding(start = 12.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (timeStyle == CenteredBottomTimeStyle.INLINE) {
                Row(
                    modifier = Modifier
                        .noRippleClickable(onClick = onToggleRemainingTime)
                        .testTag("text_time_inline"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixText(
                        text = positionText,
                        style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                    MiuixText(
                        text = " / $durationText",
                        style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                StackedTimeDisplay(
                    modifier = Modifier
                        .noRippleClickable(onClick = onToggleRemainingTime)
                        .testTag("text_time_stacked"),
                    positionText = positionText,
                    durationText = durationText,
                )
            }
            if (abLoopDurationMs != null) {
                AbLoopBottomBadge(durationMs = abLoopDurationMs)
            }
        }
        PlayerCornerControls(
            controls = bottomRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            onOpenPanel = onOpenPanel,
        )
    }
}

@Composable
private fun AbLoopBottomBadge(
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .testTag("ab_loop_bottom_badge")
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.28f))
            .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            imageVector = AppIcons.Loop,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(11.dp),
        )
        MiuixText(
            text = stringResource(R.string.ab_loop_badge, durationMs.formatAbLoopDurationShort()),
            style = MiuixTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StackedTimeDisplay(
    positionText: String,
    durationText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        MiuixText(
            text = positionText,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
            maxLines = 1,
        )
        MiuixText(
            text = durationText,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            color = Color.White.copy(alpha = 0.6f),
            maxLines = 1,
        )
    }
}

@Composable
private fun SeekbarWithSideTimes(
    position: Float,
    bufferedPosition: Float?,
    duration: Float,
    seekStepMs: Long,
    positionText: String,
    durationText: String,
    abLoopState: AbLoopState?,
    smartSkipIntro: SmartSkipSegment? = null,
    smartSkipOutro: SmartSkipSegment? = null,
    onKeepControlsVisible: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MiuixText(
            modifier = Modifier
                .noRippleClickable(onClick = onToggleRemainingTime)
                .padding(horizontal = 4.dp)
                .testTag("text_position_seekbar_sides"),
            text = positionText,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
        ModernSeekbar(
            modifier = Modifier.weight(1f),
            position = position,
            bufferedPosition = bufferedPosition,
            duration = duration,
            seekStepMs = seekStepMs,
            abLoopState = abLoopState,
            smartSkipIntro = smartSkipIntro,
            smartSkipOutro = smartSkipOutro,
            onKeepControlsVisible = onKeepControlsVisible,
            onSeek = onSeek,
            onSeekFinished = onSeekFinished,
        )
        MiuixText(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .testTag("text_duration_seekbar_sides"),
            text = durationText,
            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
            color = Color.White.copy(alpha = 0.68f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

private object NoOpIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = NoOpIndicationNode()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class NoOpIndicationNode : Modifier.Node()

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModernSeekbar(
    modifier: Modifier = Modifier,
    position: Float,
    bufferedPosition: Float?,
    duration: Float,
    seekStepMs: Long,
    abLoopState: AbLoopState?,
    smartSkipIntro: SmartSkipSegment? = null,
    smartSkipOutro: SmartSkipSegment? = null,
    onKeepControlsVisible: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val abRangeHighlight = remember(accentColor) {
        Brush.horizontalGradient(
            listOf(
                accentColor,
                Color(0xFF60A5FA),
                Color(0xFF38BDF8),
            ),
        )
    }
    val valueRange = 0f..duration.coerceAtLeast(0f)
    val sliderState = remember(valueRange) { SliderState(trackRange = valueRange) }
    val showAbLoop = abLoopState?.isActive == true && duration > 0f
    // 区间循环展开调节期间锁定进度条圆点，拖动集中用于 A/B 边界调节。
    val isSeekbarLocked = showAbLoop && abLoopState != null && (!abLoopState.isCollapsed || abLoopState.isDraggingHandle)
    val latestOnKeepControlsVisible by rememberUpdatedState(onKeepControlsVisible)

    // 播放进度推进时同步外部位置；拖动中 onValueChange 已把最新值写回 position，同值赋值无跳变
    sliderState.value = position.coerceIn(valueRange)
    val seekbarLabel = stringResource(R.string.player_controls_seekbar)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Slider(
                state = sliderState,
                enabled = !isSeekbarLocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .playerFocusableControl(
                        label = seekbarLabel,
                        shortcutKey = "←/→",
                        shape = RoundedCornerShape(10.dp),
                    )
                    .onPreviewKeyEvent { keyEvent ->
                        if (isSeekbarLocked || duration <= 0f) return@onPreviewKeyEvent false
                        val step = seekStepMs.coerceAtLeast(1_000L).toFloat()
                        val delta = when (keyEvent.key) {
                            Key.DirectionLeft -> -step
                            Key.DirectionRight -> step
                            else -> return@onPreviewKeyEvent false
                        }
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            val target = (position + delta).coerceIn(0f, duration)
                            onKeepControlsVisible()
                            onSeek(target)
                            onSeekFinished()
                        }
                        true
                    }
                    .testTag("seekbar_modern")
                    .then(
                        if (isSeekbarLocked) {
                            // 拦截未命中 A/B 手柄的进度条触摸，防止穿透触发底层全屏手势或收起控制栏。
                            Modifier.pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    latestOnKeepControlsVisible()
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                        if (event.changes.none { it.pressed }) break
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
                onValueChange = { target ->
                    if (!isSeekbarLocked) onSeek(target)
                },
                onValueChangeFinished = {
                    if (!isSeekbarLocked) onSeekFinished()
                },
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .alpha(if (isSeekbarLocked) 0.45f else 1f)
                            .border(2.dp, Color.White, CircleShape)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                },
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        enabled = true,
                        modifier = Modifier
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.3f), CircleShape)
                            .drawBehind {
                                if (bufferedPosition != null && duration > 0f) {
                                    val bufferedEnd = bufferedPosition.coerceIn(valueRange)
                                    if (bufferedEnd > state.value) {
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.4f),
                                            size = size.copy(width = size.width * (bufferedEnd / duration)),
                                            cornerRadius = CornerRadius(size.height / 2f),
                                        )
                                    }
                                }
                                if (showAbLoop && abLoopState != null) {
                                    val startFrac = (abLoopState.startMs / duration).coerceIn(0f, 1f)
                                    val endFrac = (abLoopState.endMs / duration).coerceIn(startFrac, 1f)
                                    val barHeight = size.height * 1.6f
                                    val topY = (size.height - barHeight) / 2f
                                    val startX = size.width * startFrac
                                    val segWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)
                                    drawRoundRect(
                                        brush = abRangeHighlight,
                                        topLeft = Offset(startX, topY),
                                        size = size.copy(width = segWidth, height = barHeight),
                                        cornerRadius = CornerRadius(barHeight / 2f),
                                    )
                                } else if (duration > 0f) {
                                    // 方案 C 流体浮岛：极淡渐变光影区段 + 两枚柔和发光锚点。
                                    smartSkipIntro?.let { seg ->
                                        val startFrac = (seg.startMs / duration).coerceIn(0f, 1f)
                                        val endFrac = (seg.endMs / duration).coerceIn(startFrac, 1f)
                                        val startX = size.width * startFrac
                                        val segWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)
                                        drawRoundRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color(0x3860A5FA), Color(0xB360A5FA)),
                                                startX = startX,
                                                endX = startX + segWidth,
                                            ),
                                            topLeft = Offset(startX, 0f),
                                            size = size.copy(width = segWidth),
                                            cornerRadius = CornerRadius(size.height / 2f),
                                        )
                                        val nodeCenter = Offset(x = size.width * endFrac, y = size.height / 2f)
                                        drawCircle(color = Color(0x4D93C5FD), radius = size.height * 1.45f, center = nodeCenter)
                                        drawCircle(color = Color(0xFF93C5FD), radius = size.height * 0.85f, center = nodeCenter)
                                    }
                                    smartSkipOutro?.let { seg ->
                                        val startFrac = (seg.startMs / duration).coerceIn(0f, 1f)
                                        val endFrac = (seg.endMs / duration).coerceIn(startFrac, 1f)
                                        val startX = size.width * startFrac
                                        val segWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)
                                        drawRoundRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color(0xB3A78BFA), Color(0x38A78BFA)),
                                                startX = startX,
                                                endX = startX + segWidth,
                                            ),
                                            topLeft = Offset(startX, 0f),
                                            size = size.copy(width = segWidth),
                                            cornerRadius = CornerRadius(size.height / 2f),
                                        )
                                        val nodeCenter = Offset(x = size.width * startFrac, y = size.height / 2f)
                                        drawCircle(color = Color(0x4DC4B5FD), radius = size.height * 1.45f, center = nodeCenter)
                                        drawCircle(color = Color(0xFFC4B5FD), radius = size.height * 0.85f, center = nodeCenter)
                                    }
                                }
                            },
                        colors = SliderDefaults.colors(
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.Transparent,
                        ),
                        thumbTrackGapSize = 0.dp,
                        drawStopIndicator = null,
                    )
                },
            )

            if (showAbLoop && abLoopState != null) {
                val density = LocalDensity.current
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val thumbRadiusPx = with(density) { 7.dp.toPx() }
                val handleWidthPx = with(density) { 18.dp.toPx().roundToInt().toFloat() }
                val usableWidthPx = (totalWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
                val durationLong = duration.toLong()

                val startCenterPx = thumbRadiusPx + (abLoopState.startMs / duration).coerceIn(0f, 1f) * usableWidthPx
                val endCenterPx = thumbRadiusPx + (abLoopState.endMs / duration).coerceIn(0f, 1f) * usableWidthPx

                AbLoopClampHandle(
                    label = "A",
                    contentDesc = stringResource(R.string.ab_loop_handle_start),
                    testTag = "ab_loop_handle_a",
                    isSelected = abLoopState.activeEnd == AbLoopEndpoint.START,
                    accentColor = accentColor,
                    offsetXPx = (startCenterPx - handleWidthPx / 2f).roundToInt(),
                    usableWidthPx = usableWidthPx,
                    durationMs = durationLong,
                    currentMsProvider = { abLoopState.startMs },
                    onDragStart = {
                        onKeepControlsVisible()
                        abLoopState.selectEndpoint(AbLoopEndpoint.START)
                        abLoopState.updateDraggingHandle(true)
                    },
                    onDragTargetMs = { targetMs ->
                        onKeepControlsVisible()
                        abLoopState.setStart(targetMs, durationLong)
                    },
                    onDragEnd = { abLoopState.updateDraggingHandle(false) },
                )

                AbLoopClampHandle(
                    label = "B",
                    contentDesc = stringResource(R.string.ab_loop_handle_end),
                    testTag = "ab_loop_handle_b",
                    isSelected = abLoopState.activeEnd == AbLoopEndpoint.END,
                    accentColor = accentColor,
                    offsetXPx = (endCenterPx - handleWidthPx / 2f).roundToInt(),
                    usableWidthPx = usableWidthPx,
                    durationMs = durationLong,
                    currentMsProvider = { abLoopState.endMs },
                    onDragStart = {
                        onKeepControlsVisible()
                        abLoopState.selectEndpoint(AbLoopEndpoint.END)
                        abLoopState.updateDraggingHandle(true)
                    },
                    onDragTargetMs = { targetMs ->
                        onKeepControlsVisible()
                        abLoopState.setEnd(targetMs, durationLong)
                    },
                    onDragEnd = { abLoopState.updateDraggingHandle(false) },
                )
            }
        }
    }
}

@Composable
private fun AbLoopClampHandle(
    label: String,
    contentDesc: String,
    testTag: String,
    isSelected: Boolean,
    accentColor: Color,
    offsetXPx: Int,
    usableWidthPx: Float,
    durationMs: Long,
    currentMsProvider: () -> Long,
    onDragStart: () -> Unit,
    onDragTargetMs: (Long) -> Unit,
    onDragEnd: () -> Unit,
) {
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestUsableWidthPx by rememberUpdatedState(usableWidthPx)
    val latestCurrentMsProvider by rememberUpdatedState(currentMsProvider)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragTargetMs by rememberUpdatedState(onDragTargetMs)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    var dragOriginMs by remember { mutableFloatStateOf(0f) }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }

    val bgColor = if (isSelected) accentColor else Color.White
    val textColor = if (isSelected) Color.White else accentColor
    val borderColor = if (isSelected) Color.White else accentColor

    // 尺寸、圆角与描边取整到物理像素，用 Canvas 整数坐标绘制，消除半像素抗锯齿毛边
    val density = LocalDensity.current
    val handleWidth = with(density) { 18.dp.toPx().roundToInt().toDp() }
    val handleHeight = with(density) { 22.dp.toPx().roundToInt().toDp() }
    val cornerRadiusPx = with(density) { 7.dp.toPx().roundToInt() }
    val borderWidthPx = with(density) { 1.5.dp.toPx().roundToInt() }

    Box(
        modifier = Modifier
            .offset { IntOffset(x = offsetXPx, y = 0) }
            .size(width = handleWidth, height = handleHeight)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .drawBehind {
                // 先以边框色实心绘制外轮廓，再内缩描边宽度绘制同心内填充，底色只落在描边内部，外缘抗锯齿与描边曲线保持干净。
                val widthPx = size.width.roundToInt().toFloat()
                val heightPx = size.height.roundToInt().toFloat()
                val outerRadiusPx = minOf(cornerRadiusPx.toFloat(), widthPx / 2f, heightPx / 2f)
                val strokeWidthPx = borderWidthPx.toFloat()
                drawRoundRect(
                    color = borderColor,
                    size = size.copy(width = widthPx, height = heightPx),
                    cornerRadius = CornerRadius(outerRadiusPx, outerRadiusPx),
                )
                val innerWidthPx = (widthPx - strokeWidthPx * 2f).coerceAtLeast(0f)
                val innerHeightPx = (heightPx - strokeWidthPx * 2f).coerceAtLeast(0f)
                if (innerWidthPx > 0f && innerHeightPx > 0f) {
                    val innerRadiusPx = (outerRadiusPx - strokeWidthPx).coerceAtLeast(0f)
                    drawRoundRect(
                        color = bgColor,
                        topLeft = Offset(strokeWidthPx, strokeWidthPx),
                        size = size.copy(width = innerWidthPx, height = innerHeightPx),
                        cornerRadius = CornerRadius(innerRadiusPx, innerRadiusPx),
                    )
                }
            }
            .pointerInput(testTag) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragOriginMs = latestCurrentMsProvider().toFloat()
                        dragAccumulatedPx = 0f
                        latestOnDragStart()
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulatedPx += dragAmount
                        val deltaMs = (dragAccumulatedPx / latestUsableWidthPx) * latestDurationMs
                        latestOnDragTargetMs((dragOriginMs + deltaMs).toLong())
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            maxLines = 1,
        )
    }
}
