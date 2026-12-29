package one.only.player.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.model.AppUpdateInfo
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.LocalContentColor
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
    val language = LocalConfiguration.current.locales[0].language
    val releaseNotes = remember(info.releaseNotes, language) { localizedReleaseNotes(info.releaseNotes, language) }
    var isMenuExpanded by remember { mutableStateOf(false) }
    val isDownloading = downloadState.status == AppUpdateDownloadStatus.DOWNLOADING
    val isVerifying = downloadState.status == AppUpdateDownloadStatus.VERIFYING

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
            if (releaseNotes.isNotBlank()) {
                Text(
                    releaseNotes,
                    modifier = Modifier
                        .heightIn(max = AppDialogDefaults.contentMaxHeight)
                        .verticalScroll(rememberScrollState())
                        .testTag("update_release_notes"),
                )
            }
        },
        confirmButton = {
            val modifier = Modifier.testTag("btn_update_confirm")
            if (isDownloading || (isStartingDownload && !isVerifying)) {
                DownloadProgressButton(
                    modifier = modifier,
                    percent = if (isDownloading) downloadState.progressPercent else 0,
                    canCancel = isDownloading && downloadState.downloadId >= 0L,
                    onCancel = onUpdateClick,
                )
            } else {
                TextButton(
                    modifier = modifier,
                    text = stringResource(
                        when {
                            isVerifying -> R.string.update_dialog_verifying
                            downloadState.isReadyToInstall -> R.string.update_dialog_install
                            else -> R.string.update_dialog_confirm
                        },
                    ),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    enabled = !isVerifying && info.downloadAsset != null,
                    onClick = onUpdateClick,
                )
            }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("btn_update_not_now"),
                text = stringResource(if (isStartingDownload || downloadState.isBusy) R.string.update_dialog_hide else R.string.not_now),
                onClick = onDismissRequest,
            )
        },
    )
}

@Composable
private fun DownloadProgressButton(
    percent: Int,
    canCancel: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progressLabel = stringResource(R.string.update_download_progress, percent)
    val cancelLabel = stringResource(R.string.update_dialog_cancel_download)
    Button(
        modifier = modifier.semantics {
            if (canCancel) onClick(label = cancelLabel, action = null)
        },
        colors = ButtonDefaults.buttonColorsPrimary(),
        enabled = canCancel,
        onClick = onCancel,
    ) {
        val color = LocalContentColor.current
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            inset(stroke.width / 2) {
                drawCircle(color, alpha = 0.24f, style = stroke)
                if (percent > 0) {
                    drawArc(color, startAngle = -90f, sweepAngle = 360f * percent / 100, useCenter = false, style = stroke)
                }
            }
            if (canCancel) {
                val side = 7.dp.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = center - Offset(side / 2, side / 2),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
        }
        val style = MiuixTheme.textStyles.button
        // 数字与中文的字体度量不同，按同排「收起」的单行高度对齐。
        val labelHeight = rememberTextMeasurer().measure(stringResource(R.string.update_dialog_hide), style, maxLines = 1).size.height
        Text(
            text = stringResource(R.string.percent, percent),
            modifier = Modifier
                .padding(start = 6.dp)
                .heightIn(min = with(LocalDensity.current) { labelHeight.toDp() })
                .wrapContentHeight()
                .clearAndSetSemantics { contentDescription = progressLabel },
            style = style,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
            maxLines = 1,
        )
    }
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
