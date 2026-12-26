package one.only.player.core.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.model.AppUpdateInfo
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.extensions.statusText
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppUpdateDialog(
    info: AppUpdateInfo,
    downloadState: AppUpdateDownloadState,
    isStartingDownload: Boolean,
    onUpdateClick: () -> Unit,
    onIgnoreClick: () -> Unit,
    onOpenReleaseClick: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].language
    val releaseNotes = remember(info.releaseNotes, language) { localizedReleaseNotes(info.releaseNotes, language) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    val isBusy = isStartingDownload || downloadState.isBusy

    AppDialog(
        modifier = Modifier.testTag("dialog_app_update"),
        title = stringResource(R.string.update_dialog_title, info.latestVersion),
        onDismissRequest = onDismissRequest,
        titleAction = {
            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                        .clickable(role = Role.Button) { isMenuExpanded = true }
                        .testTag("btn_update_more"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.MoreVert,
                        contentDescription = stringResource(R.string.update_dialog_more),
                        modifier = Modifier.size(19.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
                AppPopupMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = { isMenuExpanded = false },
                    useWindowHost = true,
                    groups = listOf(
                        listOf(
                            AppPopupMenuItem(stringResource(R.string.update_dialog_ignore), "menu_update_ignore", onClick = onIgnoreClick),
                            AppPopupMenuItem(stringResource(R.string.update_dialog_release_page), "menu_update_release_page", onClick = onOpenReleaseClick),
                        ),
                    ),
                )
            }
        },
        content = {
            Column(
                modifier = Modifier.heightIn(max = AppDialogDefaults.contentMaxHeight).verticalScroll(rememberScrollState()),
            ) {
                if (releaseNotes.isNotBlank()) Text(releaseNotes, modifier = Modifier.testTag("update_release_notes"))
                info.downloadAsset?.let { asset ->
                    Text(
                        stringResource(R.string.update_download_size, Formatter.formatFileSize(context, asset.sizeBytes)),
                        modifier = Modifier.testTag("update_download_size"),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                val status = when {
                    isStartingDownload -> stringResource(R.string.update_download_progress, 0)
                    downloadState.status != AppUpdateDownloadStatus.IDLE -> downloadState.statusText()
                    info.downloadAsset == null -> stringResource(R.string.update_download_missing_asset)
                    else -> ""
                }
                if (status.isNotEmpty()) Text(status, modifier = Modifier.testTag("update_download_status"))
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("btn_update_confirm"),
                text = stringResource(if (downloadState.isReadyToInstall) R.string.update_dialog_install else R.string.update_dialog_confirm),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                enabled = !isBusy && info.downloadAsset != null,
                onClick = onUpdateClick,
            )
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("btn_update_not_now"),
                text = stringResource(R.string.not_now),
                onClick = onDismissRequest,
            )
        },
    )
}

private fun localizedReleaseNotes(body: String, language: String): String {
    // 发布日志固定为英文、分隔线、中文；测试版的单语日志保留原文。
    val sections = body.split(Regex("""(?m)^---[ \t]*\r?$"""), limit = 2)
    val notes = if (language == "zh") sections.last() else sections.first()
    return notes.trim().lineSequence().joinToString("\n") { line ->
        val text = line.replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1").replace("`", "")
        when {
            text.startsWith("- ") -> "• ${text.removePrefix("- ")}"
            text.startsWith("## ") -> text.removePrefix("## ")
            else -> text
        }
    }
}
