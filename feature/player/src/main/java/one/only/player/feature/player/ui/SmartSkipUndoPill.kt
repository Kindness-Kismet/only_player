package one.only.player.feature.player.ui

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.player.state.SmartSkipKind
import one.only.player.feature.player.state.SmartSkipUndoPrompt
import one.only.player.feature.player.ui.panel.playerTranslucentIndicatorSurface
import one.only.player.feature.player.ui.panel.rememberPlayerPanelTokens
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val IntroCountdownFillColor = Color(0x4238BDF8)
private val OutroCountdownFillColor = Color(0x47A78BFA)

// 方案 C 右下角极简双态撤销胶囊，背景自带随 5 秒倒计时平滑消退的进度填充。
@Composable
internal fun SmartSkipUndoPill(
    prompt: SmartSkipUndoPrompt,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberPlayerPanelTokens()
    var remainingFraction by remember(prompt) { mutableFloatStateOf(1f) }
    val fillColor = when (prompt.kind) {
        SmartSkipKind.INTRO -> IntroCountdownFillColor
        SmartSkipKind.OUTRO -> OutroCountdownFillColor
    }
    val actionLabel = stringResource(
        when (prompt.kind) {
            SmartSkipKind.INTRO -> R.string.smart_skip_skipped_intro
            SmartSkipKind.OUTRO -> R.string.smart_skip_skipped_outro
        },
    )
    val undoText = stringResource(R.string.smart_skip_undo)
    val fullDescription = "$actionLabel · $undoText"

    LaunchedEffect(prompt) {
        while (true) {
            val elapsed = (SystemClock.elapsedRealtime() - prompt.createdAtElapsedMs).coerceAtLeast(0L)
            val fraction = (1f - elapsed.toFloat() / prompt.durationMs.toFloat()).coerceIn(0f, 1f)
            remainingFraction = fraction
            if (fraction <= 0f) break
            withFrameNanos { }
        }
    }

    Box(
        modifier = modifier
            .height(38.dp)
            .playerTranslucentIndicatorSurface(tokens = tokens, shape = CircleShape)
            .clip(CircleShape)
            .drawBehind {
                if (remainingFraction > 0f) {
                    drawRect(
                        color = fillColor,
                        size = size.copy(width = size.width * remainingFraction),
                    )
                }
            }
            .clickable(onClick = onUndo)
            .semantics { contentDescription = fullDescription }
            .testTag("btn_smart_skip_undo"),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(
                imageVector = AppIcons.ArrowBack,
                contentDescription = null,
                tint = tokens.contentColor,
                modifier = Modifier.size(16.dp),
            )
            MiuixText(
                text = actionLabel,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = tokens.contentColor,
                maxLines = 1,
                softWrap = false,
            )
            MiuixText(
                text = "·",
                style = MiuixTheme.textStyles.footnote1,
                color = tokens.secondaryContentColor,
                maxLines = 1,
            )
            MiuixText(
                text = undoText,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Bold,
                color = tokens.accentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
