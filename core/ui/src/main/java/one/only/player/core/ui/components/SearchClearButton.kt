package one.only.player.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import one.only.player.core.ui.R
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SearchClearButton(
    query: String,
    testTag: String,
    onClear: () -> Unit,
    isEnabled: Boolean = true,
) {
    AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
        Icon(
            painter = painterResource(R.drawable.ic_search_cleanup),
            contentDescription = stringResource(R.string.clear_search),
            modifier = Modifier
                .padding(start = SearchBarDefaults.TrailingIconStartPadding, end = SearchBarDefaults.TrailingIconEndPadding)
                .testTag(testTag)
                .clip(CircleShape)
                .clickable(enabled = isEnabled, role = Role.Button, onClick = onClear),
            tint = MiuixTheme.colorScheme.onSurfaceContainerHighest,
        )
    }
}
