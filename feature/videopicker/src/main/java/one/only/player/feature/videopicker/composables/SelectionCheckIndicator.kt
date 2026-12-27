package one.only.player.feature.videopicker.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SelectionCheckIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isSelected,
        modifier = modifier,
        enter = fadeIn(tween(150)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 480f), initialScale = 0.5f),
        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.5f),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primary)
                .testTag("selection_check_indicator"),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(
                symbol = MiuixIcons.Symbol.Ok,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
