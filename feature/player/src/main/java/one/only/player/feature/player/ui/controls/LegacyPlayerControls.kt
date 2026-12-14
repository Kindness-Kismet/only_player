package one.only.player.feature.player.ui.controls

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.copy
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.extensions.formatted
import one.only.player.feature.player.extensions.noRippleClickable
import one.only.player.feature.player.state.MediaPresentationState
import one.only.player.feature.player.state.durationFormatted
import one.only.player.feature.player.ui.MenuRoute
import one.only.player.feature.player.ui.PlayerControlAction
import one.only.player.feature.player.ui.PlayerControlBinding
import one.only.player.feature.player.ui.resolve
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

// MIUIX 模式播放器复刻上游 beta 原版控件: 不走设计系统门面与玻璃底衬, 行为与上游逐项对齐;
// M3/COUI 继续使用各自的新控件实现, 两套实现以本文件的 Legacy 前缀隔离便于跟 beta 同步。

@Composable
internal fun LegacyControlsTopModernView(
    modifier: Modifier = Modifier,
    title: String,
    onBackClick: () -> Unit,
    onMenuClick: () -> Unit,
    topRightControls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(systemBarsPadding.copy(bottom = 0.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIconButton(
            modifier = Modifier.testTag("btn_back"),
            onClick = onBackClick,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.ArrowBack,
                contentDescription = stringResource(R.string.navigate_up),
                tint = Color.White,
            )
        }
        MiuixText(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            text = title,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LegacyPlayerCornerControls(
            controls = topRightControls,
            bindings = bindings,
            maxVisibleControls = maxVisibleControls,
            onOpenPanel = onOpenPanel,
        )
        MiuixIconButton(
            modifier = Modifier.testTag("btn_menu"),
            onClick = onMenuClick,
        ) {
            MiuixIcon(
                modifier = Modifier.size(24.dp),
                imageVector = AppIcons.Menu,
                contentDescription = stringResource(R.string.menu),
                tint = Color.White,
            )
        }
    }
}

@Composable
internal fun LegacyControlsBottomModernView(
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
) {
    val systemBarsPadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val controlsVisibilityState = LocalControlsVisibilityState.current
    val displayedPosition = pendingSeekPosition ?: mediaPresentationState.position
    val displayedPendingPosition = (mediaPresentationState.duration - displayedPosition).coerceAtLeast(0L)
    Column(
        modifier = modifier
            .padding(systemBarsPadding)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LegacyModernSeekbar(
            modifier = Modifier.padding(
                playerProgressHorizontalPadding(
                    containerHorizontalPadding = 8.dp,
                    trackEdgeInset = 7.dp,
                ),
            ),
            position = displayedPosition.toFloat(),
            bufferedPosition = if (mediaPresentationState.isNetworkSource && pendingSeekPosition == null) {
                mediaPresentationState.bufferedPosition.toFloat()
            } else {
                null
            },
            duration = mediaPresentationState.duration.toFloat(),
            onSeek = {
                controlsVisibilityState?.showControls()
                onSeek(it.toLong())
            },
            onSeekFinished = { onSeekEnd() },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalIndication provides LegacyNoOpIndication) {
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
            var shouldShowPendingPosition by rememberSaveable { mutableStateOf(false) }
            val positionText = when (shouldShowPendingPosition) {
                true -> "-${displayedPendingPosition.milliseconds.formatted()}"
                false -> displayedPosition.milliseconds.formatted()
            }
            Column(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .noRippleClickable {
                        shouldShowPendingPosition = !shouldShowPendingPosition
                    },
                verticalArrangement = Arrangement.Center,
            ) {
                MiuixText(
                    text = positionText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White,
                    maxLines = 1,
                )
                MiuixText(
                    text = mediaPresentationState.durationFormatted,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                )
            }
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
            LegacyPlayerCornerControls(
                controls = bottomRightControls,
                bindings = bindings,
                maxVisibleControls = maxVisibleControls,
                onOpenPanel = onOpenPanel,
            )
        }
    }
}

private object LegacyNoOpIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = LegacyLegacyNoOpIndicationNode()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class LegacyLegacyNoOpIndicationNode : Modifier.Node()

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegacyModernSeekbar(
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

// 顶栏和底栏共用：按编排顺序摆出角落按钮
@Composable
internal fun LegacyPlayerCornerControls(
    controls: List<PlayerControl>,
    bindings: Map<PlayerControl, PlayerControlBinding>,
    maxVisibleControls: Int,
    onOpenPanel: (MenuRoute) -> Unit,
) {
    val resolvedBindings = bindings.resolve(controls)
    if (resolvedBindings.isEmpty()) return

    val scrollState = rememberScrollState()
    val controlsVisibilityState = LocalControlsVisibilityState.current
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            controlsVisibilityState?.showControls(duration = Duration.INFINITE)
        } else {
            controlsVisibilityState?.showControls()
        }
    }

    Row(
        modifier = Modifier
            .widthIn(max = LegacyPlayerCornerControlSize * maxVisibleControls)
            .horizontalScroll(scrollState),
    ) {
        resolvedBindings.forEach { binding ->
            LegacyPlayerCornerControlButton(
                binding = binding,
                onClick = {
                    when (val action = binding.action) {
                        is PlayerControlAction.OpenPanel -> onOpenPanel(action.route)
                        is PlayerControlAction.Execute -> action.onExecute()
                    }
                },
            )
        }
    }
}

@Composable
internal fun LegacyPlayerCornerControlButton(
    binding: PlayerControlBinding,
    onClick: () -> Unit,
) {
    MiuixIconButton(
        modifier = Modifier
            .size(LegacyPlayerCornerControlSize)
            .testTag(binding.cornerTestTag),
        onClick = onClick,
        enabled = binding.isEnabled,
    ) {
        MiuixIcon(
            modifier = Modifier.size(24.dp),
            imageVector = binding.icon,
            contentDescription = binding.label,
            tint = if (binding.isEnabled) Color.White else Color.White.copy(alpha = 0.4f),
        )
    }
}

private val LegacyPlayerCornerControlSize = 40.dp
