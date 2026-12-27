package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import one.only.player.core.ui.R
import one.only.player.core.ui.components.MediaMessageState
import one.only.player.core.ui.designsystem.AppIcons

@Composable
fun NoVideosFound(
    contentPadding: PaddingValues,
    message: String? = null,
) {
    MediaMessageState(
        icon = AppIcons.PlayCircle,
        title = stringResource(id = R.string.no_videos_found),
        contentPadding = contentPadding,
        message = message,
    )
}
