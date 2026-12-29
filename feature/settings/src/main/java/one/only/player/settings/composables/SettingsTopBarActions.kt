package one.only.player.settings.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import one.only.player.core.ui.components.AppIconButton
import one.only.player.core.ui.components.AppPopupPanel
import one.only.player.core.ui.components.SettingsGroupGap
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun SettingsPreviewButton(
    description: String,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val previewWidth = with(LocalDensity.current) { (windowWidth.toDp() - 32.dp).coerceIn(0.dp, 480.dp) }
    Box {
        AppIconButton(
            onClick = { expanded = true },
            isHeldDown = expanded,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = AppIcons.Image,
                contentDescription = description,
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        AppPopupPanel(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            width = previewWidth,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
                content = content,
            )
        }
    }
}

@Composable
internal fun SettingsResetButton(
    description: String,
    testTag: String,
    onClick: () -> Unit,
) {
    AppIconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Icon(
            imageVector = AppIcons.History,
            contentDescription = description,
            tint = MiuixTheme.colorScheme.onBackground,
        )
    }
}
