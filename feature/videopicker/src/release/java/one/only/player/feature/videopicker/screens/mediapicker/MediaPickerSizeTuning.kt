package one.only.player.feature.videopicker.screens.mediapicker

import androidx.compose.runtime.Composable
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Video

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun MediaPickerSizeTuning(
    isEnabled: Boolean,
    shouldShowControls: Boolean,
    preferences: ApplicationPreferences,
    sampleVideo: Video?,
    content: @Composable () -> Unit,
) {
    content()
}
