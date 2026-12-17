package one.only.player.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R as coreUiR
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.cast.CastErrorReason
import one.only.player.feature.player.cast.CastPhase
import one.only.player.feature.player.cast.CastSessionState
import one.only.player.feature.player.cast.CastTransportState
import one.only.player.feature.player.ui.panel.controlBlurRadiusPill
import one.only.player.feature.player.ui.panel.controlBlurRadiusPrimary
import one.only.player.feature.player.ui.panel.controlBlurRadiusSecondary
import one.only.player.feature.player.ui.panel.playerFrostedControlSurface
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 方案 A 浮岛遥控台居中舞台：保留上下原生播控条，安全区避让顶底栏防重叠。
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CastStageOverlay(
    castState: CastSessionState,
    shouldShowPlayPauseAction: Boolean = false,
    onTogglePlayPause: () -> Unit = {},
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onSwitchDevice: () -> Unit,
    onDisconnect: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (castState.phase == CastPhase.IDLE) return

    val accentColor = MaterialTheme.colorScheme.primary
    val safeDrawingPadding = WindowInsets.safeDrawing.asPaddingValues()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xD6151B28),
                        Color(0xEB080B12),
                    ),
                ),
            )
            .padding(safeDrawingPadding)
            // 预留顶栏与底栏高度，横屏小屏下居中徽章与胶囊也不会与播控栏重叠。
            .padding(top = 56.dp, bottom = 92.dp, start = 20.dp, end = 20.dp)
            .testTag("cast_stage_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        when (castState.phase) {
            CastPhase.CONNECTING -> CastConnectingBadge(
                deviceName = castState.activeDevice?.friendlyName.orEmpty(),
                accentColor = accentColor,
            )

            CastPhase.ACTIVE -> CastActiveStage(
                castState = castState,
                accentColor = accentColor,
                shouldShowPlayPauseAction = shouldShowPlayPauseAction,
                onTogglePlayPause = onTogglePlayPause,
                onVolumeDown = onVolumeDown,
                onVolumeUp = onVolumeUp,
                onSwitchDevice = onSwitchDevice,
                onDisconnect = onDisconnect,
            )

            CastPhase.ERROR -> CastErrorCard(
                errorReason = castState.errorReason ?: CastErrorReason.CONNECT_FAILED,
                accentColor = accentColor,
                onRetry = onRetry,
                onResumeLocal = onDisconnect,
            )

            CastPhase.IDLE -> Unit
        }
    }
}

@Composable
private fun CastConnectingBadge(
    deviceName: String,
    accentColor: Color,
) {
    Row(
        modifier = Modifier
            .playerFrostedControlSurface(
                shape = CircleShape,
                containerColor = CAST_BADGE_BLUR_TINT,
                fallbackContainerColor = CAST_BADGE_BACKGROUND,
                borderColor = CAST_BADGE_BORDER,
                blurRadius = controlBlurRadiusPill(),
            )
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("cast_connecting_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.2.dp,
            color = accentColor,
        )
        MiuixText(
            text = stringResource(coreUiR.string.cast_connecting_to, deviceName),
            color = Color.White,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CastActiveStage(
    castState: CastSessionState,
    accentColor: Color,
    shouldShowPlayPauseAction: Boolean,
    onTogglePlayPause: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onSwitchDevice: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val deviceName = castState.activeDevice?.friendlyName.orEmpty()
    val transportLabel = when (castState.transportState) {
        CastTransportState.PLAYING -> stringResource(coreUiR.string.cast_status_playing)
        CastTransportState.PAUSED -> stringResource(coreUiR.string.cast_status_paused)
        CastTransportState.BUFFERING -> stringResource(coreUiR.string.cast_status_buffering)
        CastTransportState.STOPPED -> stringResource(coreUiR.string.cast_status_paused)
    }
    val volumeLabel = if (castState.isTvMuted) {
        stringResource(coreUiR.string.cast_tv_muted)
    } else {
        stringResource(coreUiR.string.cast_tv_volume, castState.tvVolume)
    }

    Column(
        modifier = Modifier.widthIn(max = 460.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .playerFrostedControlSurface(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = CAST_BADGE_BLUR_TINT,
                    fallbackContainerColor = CAST_BADGE_BACKGROUND,
                    borderColor = CAST_BADGE_BORDER,
                    blurRadius = controlBlurRadiusPill(),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("cast_active_badge"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                MiuixIcon(
                    imageVector = AppIcons.Cast,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MiuixText(
                    text = stringResource(coreUiR.string.cast_casting_to, deviceName),
                    color = Color.White,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MiuixText(
                    text = "$transportLabel · $volumeLabel",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (shouldShowPlayPauseAction) {
                val isPlaying = castState.transportState == CastTransportState.PLAYING
                Box(
                    modifier = Modifier
                        .testTag("btn_cast_play_pause")
                        .height(CAST_ACTION_PILL_HEIGHT)
                        .playerFrostedControlSurface(
                            shape = CircleShape,
                            containerColor = CAST_PRIMARY_PILL_BLUR_TINT,
                            fallbackContainerColor = Color.White.copy(alpha = 0.16f),
                            borderColor = Color.White.copy(alpha = 0.2f),
                            blurRadius = controlBlurRadiusPrimary(),
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(
                        imageVector = if (isPlaying) AppIcons.Pause else AppIcons.Play,
                        contentDescription = stringResource(coreUiR.string.player_controls_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            CastGlassPillButton(
                text = stringResource(coreUiR.string.cast_volume_down),
                testTag = "btn_cast_vol_down",
                onClick = onVolumeDown,
            )
            CastGlassPillButton(
                text = stringResource(coreUiR.string.cast_volume_up),
                testTag = "btn_cast_vol_up",
                onClick = onVolumeUp,
            )
            CastGlassPillButton(
                text = stringResource(coreUiR.string.cast_switch_device),
                testTag = "btn_cast_switch_device",
                onClick = onSwitchDevice,
            )
            CastGlassPillButton(
                text = stringResource(coreUiR.string.cast_disconnect),
                testTag = "btn_cast_disconnect",
                isDanger = true,
                onClick = onDisconnect,
            )
        }
    }
}

@Composable
private fun CastGlassPillButton(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    isDanger: Boolean = false,
) {
    val blurTintColor = if (isDanger) CAST_DANGER_BLUR_TINT else CAST_PILL_BLUR_TINT
    val fallbackBackgroundColor = if (isDanger) CAST_DANGER_BACKGROUND else Color.White.copy(alpha = 0.12f)
    val borderColor = if (isDanger) CAST_DANGER_BORDER else Color.White.copy(alpha = 0.16f)
    val textColor = if (isDanger) CAST_DANGER_TEXT else Color.White

    Box(
        modifier = Modifier
            .testTag(testTag)
            .height(CAST_ACTION_PILL_HEIGHT)
            .playerFrostedControlSurface(
                shape = CircleShape,
                containerColor = blurTintColor,
                fallbackContainerColor = fallbackBackgroundColor,
                borderColor = borderColor,
                blurRadius = controlBlurRadiusSecondary(),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = text,
            color = textColor,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun CastErrorCard(
    errorReason: CastErrorReason,
    accentColor: Color,
    onRetry: () -> Unit,
    onResumeLocal: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .playerFrostedControlSurface(
                shape = RoundedCornerShape(22.dp),
                containerColor = CAST_ERROR_BLUR_TINT,
                fallbackContainerColor = Color(0xE0241318),
                borderColor = CAST_DANGER_BORDER,
                blurRadius = controlBlurRadiusPill(),
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("cast_error_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MiuixText(
            text = stringResource(coreUiR.string.cast_error_title),
            color = CAST_DANGER_TEXT,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
        )
        MiuixText(
            text = stringResource(errorReason.toMessageResId()),
            color = Color.White.copy(alpha = 0.78f),
            style = MiuixTheme.textStyles.footnote1,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_cast_retry")
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
                    .clickable(onClick = onRetry)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                MiuixText(
                    text = stringResource(coreUiR.string.cast_retry),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_cast_resume_local")
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onResumeLocal)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                MiuixText(
                    text = stringResource(coreUiR.string.cast_resume_local),
                    color = Color.White,
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private val CAST_ACTION_PILL_HEIGHT = 36.dp
private val CAST_BADGE_BLUR_TINT = Color(0xB8161A24)
private val CAST_BADGE_BACKGROUND = Color(0xCC161A24)
private val CAST_BADGE_BORDER = Color.White.copy(alpha = 0.16f)
private val CAST_PRIMARY_PILL_BLUR_TINT = Color(0xA6202634)
private val CAST_PILL_BLUR_TINT = Color(0x99181D29)
private val CAST_DANGER_BLUR_TINT = Color(0x99381820)
private val CAST_DANGER_BACKGROUND = Color(0x38FF5B66)
private val CAST_DANGER_BORDER = Color(0x66FF5B66)
private val CAST_DANGER_TEXT = Color(0xFFFFA3A8)
private val CAST_ERROR_BLUR_TINT = Color(0xCC241318)
