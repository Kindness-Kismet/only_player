package one.only.player.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.only.player.core.model.PlayerControl
import one.only.player.core.ui.R
import one.only.player.feature.player.LocalControlsVisibilityState
import one.only.player.feature.player.extensions.noRippleClickable
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Stable
internal data class FocusedControlHint(
    val label: String,
    val shortcutKey: String? = null,
)

@Stable
internal class PlayerInputHintsState {
    var isKeyboardOrRemoteMode by mutableStateOf(false)
        private set

    var focusedHint by mutableStateOf<FocusedControlHint?>(null)
        private set

    val primaryPlayFocusRequester: FocusRequester = FocusRequester()
    val unlockFocusRequester: FocusRequester = FocusRequester()

    fun markKeyboardOrRemoteActive() {
        isKeyboardOrRemoteMode = true
    }

    fun markPointerTouch() {
        isKeyboardOrRemoteMode = false
        focusedHint = null
    }

    fun reportFocused(hint: FocusedControlHint) {
        focusedHint = hint
    }

    fun clearFocused(label: String) {
        if (focusedHint?.label == label) {
            focusedHint = null
        }
    }
}

internal val LocalPlayerInputHintsState = compositionLocalOf<PlayerInputHintsState?> { null }

internal fun PlayerControl.shortcutKey(): String? = when (this) {
    PlayerControl.SUBTITLE -> "C"
    PlayerControl.AUDIO -> "A"
    PlayerControl.MUTE -> "M"
    PlayerControl.LOCK -> "L"
    else -> null
}

// 为遥控器/键盘聚焦的播放器控件提供高对比焦点环，并同步底部焦点提示。
internal fun Modifier.playerFocusableControl(
    label: String,
    shortcutKey: String? = null,
    shape: Shape = CircleShape,
): Modifier = composed {
    val hintsState = LocalPlayerInputHintsState.current
    val controlsVisibilityState = LocalControlsVisibilityState.current
    val accentColor = MaterialTheme.colorScheme.primary
    var isFocused by remember { mutableStateOf(false) }

    this
        .onFocusChanged { focusState ->
            val nowFocused = focusState.isFocused
            isFocused = nowFocused
            if (nowFocused) {
                hintsState?.markKeyboardOrRemoteActive()
                hintsState?.reportFocused(FocusedControlHint(label = label, shortcutKey = shortcutKey))
                if (controlsVisibilityState?.isControlsLocked != true) {
                    controlsVisibilityState?.showControls()
                }
            } else {
                hintsState?.clearFocused(label)
            }
        }
        .graphicsLayer {
            val scale = if (isFocused) 1.08f else 1f
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (isFocused) {
                Modifier
                    .background(Color.White.copy(alpha = 0.22f), shape)
                    .border(2.dp, accentColor, shape)
                    .border(1.dp, Color.White.copy(alpha = 0.85f), shape)
            } else {
                Modifier
            },
        )
}

@Composable
internal fun PlayerKeyboardHintBar(
    hintsState: PlayerInputHintsState,
    onOpenShortcutsOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focused = hintsState.focusedHint
    val accentColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .testTag("player_keyboard_hint_bar")
            .clip(CircleShape)
            .background(Color(0xCC111318))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onOpenShortcutsOverlay)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (focused != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.28f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    text = focused.label,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                focused.shortcutKey?.let { keyLabel ->
                    KeycapBadge(text = keyLabel)
                }
            }
            MiuixText(
                text = stringResource(R.string.player_key_hint_focused_bar, focused.label)
                    .substringAfter("· ", missingDelimiterValue = "Enter · Back · H"),
                style = MiuixTheme.textStyles.footnote2,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            MiuixText(
                text = stringResource(R.string.player_key_hint_bar),
                style = MiuixTheme.textStyles.footnote2,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun KeyboardShortcutsOverlay(
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .noRippleClickable(onClick = onDismiss)
            .testTag("overlay_keyboard_shortcuts"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xEB181A20))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                .noRippleClickable {}
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.player_shortcuts_title),
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                KeycapBadge(text = "Esc / H")
            }

            ShortcutSection(
                title = stringResource(R.string.player_shortcuts_section_playback),
                rows = listOf(
                    "Space / K" to stringResource(R.string.player_shortcut_play_pause),
                    "Space (Hold)" to stringResource(R.string.player_shortcut_temp_speed),
                    "← / →" to stringResource(R.string.player_shortcut_seek),
                    "P / N" to stringResource(R.string.player_shortcut_prev_next),
                ),
            )

            ShortcutSection(
                title = stringResource(R.string.player_shortcuts_section_audio_screen),
                rows = listOf(
                    "↑ / ↓" to stringResource(R.string.player_shortcut_volume),
                    "M" to stringResource(R.string.player_shortcut_mute),
                    "L" to stringResource(R.string.player_shortcut_lock),
                ),
            )

            ShortcutSection(
                title = stringResource(R.string.player_shortcuts_section_navigation),
                rows = listOf(
                    "Enter / OK" to stringResource(R.string.player_shortcut_focus),
                    "Menu" to stringResource(R.string.player_shortcut_menu),
                    "C" to stringResource(R.string.player_shortcut_subtitles),
                    "A" to stringResource(R.string.player_shortcut_audio),
                    "H / F1" to stringResource(R.string.player_shortcut_help),
                    "Esc / Back" to stringResource(R.string.player_shortcut_back),
                ),
            )
        }
    }
}

@Composable
private fun ShortcutSection(
    title: String,
    rows: List<Pair<String, String>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixText(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
        rows.forEach { (keys, label) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiuixText(
                    modifier = Modifier.weight(1f),
                    text = label,
                    style = MiuixTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Spacer(modifier = Modifier.widthIn(min = 4.dp))
                KeycapBadge(text = keys)
            }
        }
    }
}

@Composable
internal fun KeycapBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    MiuixText(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        fontWeight = FontWeight.Medium,
        color = Color.White,
        maxLines = 1,
        softWrap = false,
    )
}
