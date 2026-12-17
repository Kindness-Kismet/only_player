package one.only.player.feature.player.ui.controls

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.CenteredBottomTimeStyle
import one.only.player.core.model.PlayerControl
import one.only.player.core.model.PlayerControlsLayout
import one.only.player.core.model.isCentered
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.extensions.noRippleClickable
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
    positionOverrideMs: Long? = null,
    durationOverrideMs: Long? = null,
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

    Column(
        modifier = modifier
            .padding(systemBarsPadding)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val isSeekbarSidesMode = controlsLayout.isCentered &&
            centeredBottomTimeStyle == CenteredBottomTimeStyle.SEEKBAR_SIDES
        if (isSeekbarSidesMode) {
            SeekbarWithSideTimes(
                position = displayedPosition.toFloat(),
                bufferedPosition = bufferedPosition,
                duration = effectiveDuration.toFloat(),
                positionText = positionText,
                durationText = durationText,
                onToggleRemainingTime = toggleRemainingTime,
                onSeek = handleSeek,
                onSeekFinished = onSeekEnd,
            )
            val resolvedBottomControls = bindings.resolve(bottomRightControls)
            if (resolvedBottomControls.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerCornerControls(
                        controls = bottomRightControls,
                        bindings = bindings,
                        maxVisibleControls = maxVisibleControls,
                        onOpenPanel = onOpenPanel,
                    )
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
            onSeek = handleSeek,
            onSeekFinished = onSeekEnd,
        )

        if (controlsLayout.isCentered) {
            CenteredBottomActionRow(
                timeStyle = centeredBottomTimeStyle,
                positionText = positionText,
                durationText = durationText,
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
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    bottomRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalIndication provides NoOpIndication) {
            MiuixIconButton(
                modifier = Modifier.testTag("btn_play_pause_modern"),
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
                        contentDescription = stringResource(R.string.player_controls_play_pause),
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
            modifier = Modifier.testTag("btn_previous_modern"),
            onClick = onPreviousClick,
            enabled = hasPrevious,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.SkipPrevious,
                contentDescription = stringResource(R.string.player_controls_previous),
                tint = if (hasPrevious) Color.White else Color.White.copy(alpha = 0.4f),
            )
        }
        MiuixIconButton(
            modifier = Modifier.testTag("btn_next_modern"),
            onClick = onNextClick,
            enabled = hasNext,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.SkipNext,
                contentDescription = stringResource(R.string.player_controls_next),
                tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.4f),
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
        // 左侧时间区吸收剩余宽度，避免大字号或长视频时长把右下角按钮挤出屏幕。
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
                .padding(start = 12.dp, end = 8.dp),
            contentAlignment = Alignment.CenterStart,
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
    positionText: String,
    durationText: String,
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
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val valueRange = 0f..duration.coerceAtLeast(0f)
    val sliderState = remember(valueRange) { SliderState(trackRange = valueRange) }

    // 播放进度推进时同步外部位置；拖动中 onValueChange 已把最新值写回 position，同值赋值无跳变
    sliderState.value = position.coerceIn(valueRange)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Slider(
            state = sliderState,
            modifier = modifier
                .fillMaxWidth()
                .testTag("seekbar_modern"),
            onValueChange = onSeek,
            onValueChangeFinished = onSeekFinished,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .border(2.dp, Color.White, CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.3f), CircleShape)
                        .drawBehind {
                            if (bufferedPosition == null || duration <= 0f) return@drawBehind
                            val bufferedEnd = bufferedPosition.coerceIn(valueRange)
                            if (bufferedEnd <= state.value) return@drawBehind
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.4f),
                                size = size.copy(width = size.width * (bufferedEnd / duration)),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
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
    }
}
