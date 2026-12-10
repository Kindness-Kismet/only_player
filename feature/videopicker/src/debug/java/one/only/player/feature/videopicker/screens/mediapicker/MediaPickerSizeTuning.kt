package one.only.player.feature.videopicker.screens.mediapicker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Folder
import one.only.player.core.model.MediaLayoutMode
import one.only.player.core.model.Video
import one.only.player.core.ui.R
import one.only.player.core.ui.components.ResetIconButton
import one.only.player.feature.videopicker.composables.FolderItem
import one.only.player.feature.videopicker.composables.LocalMediaThumbnailSizes
import one.only.player.feature.videopicker.composables.LocalMediaTitleLineCount
import one.only.player.feature.videopicker.composables.MediaThumbnailSizes
import one.only.player.feature.videopicker.composables.VideoItem
import one.only.player.feature.videopicker.composables.libraryListThumbWidth
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MediaPickerSizeTuning(
    isEnabled: Boolean,
    shouldShowControls: Boolean,
    preferences: ApplicationPreferences,
    sampleVideo: Video?,
    content: @Composable () -> Unit,
) {
    val defaultVideoWidthDp = libraryListThumbWidth().value.roundToInt()
    var folderIconSizeDp by rememberSaveable { mutableIntStateOf(DEFAULT_FOLDER_ICON_SIZE_DP) }
    var videoWidthDp by rememberSaveable { mutableIntStateOf(defaultVideoWidthDp) }
    var titleLineCount by rememberSaveable { mutableIntStateOf(2) }
    var shouldUseEnglishSamples by rememberSaveable { mutableStateOf(false) }
    if (!isEnabled) {
        content()
        return
    }

    val sizes = remember(folderIconSizeDp, videoWidthDp) {
        MediaThumbnailSizes(folderIconSizeDp.dp, videoWidthDp.dp)
    }
    CompositionLocalProvider(
        LocalMediaThumbnailSizes provides sizes,
        LocalMediaTitleLineCount provides titleLineCount,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (shouldShowControls) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag("home_media_size_tuning"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.debug_media_size_tuning_title),
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                        ResetIconButton(
                            modifier = Modifier.testTag("btn_home_media_size_reset"),
                            contentDescription = stringResource(R.string.debug_media_size_tuning_reset),
                            onClick = {
                                folderIconSizeDp = DEFAULT_FOLDER_ICON_SIZE_DP
                                videoWidthDp = defaultVideoWidthDp
                                titleLineCount = 2
                            },
                        )
                    }
                    MediaSizeSlider(
                        title = stringResource(R.string.debug_media_size_tuning_folder_icon, folderIconSizeDp),
                        value = folderIconSizeDp,
                        valueRange = FOLDER_ICON_SIZE_RANGE,
                        testTag = "slider_home_folder_icon_size",
                        onValueChange = { folderIconSizeDp = it },
                    )
                    MediaSizeSlider(
                        title = stringResource(R.string.debug_media_size_tuning_video_preview, videoWidthDp),
                        value = videoWidthDp,
                        valueRange = VIDEO_WIDTH_RANGE,
                        testTag = "slider_home_video_preview_size",
                        onValueChange = { videoWidthDp = it },
                    )
                    MediaTitleLineCountRow(
                        lineCount = titleLineCount,
                        onLineCountChange = { titleLineCount = it },
                    )
                    Row(
                        modifier = Modifier.padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.debug_media_size_tuning_long_names),
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                        TextButton(
                            text = stringResource(
                                if (shouldUseEnglishSamples) {
                                    R.string.debug_media_size_tuning_chinese
                                } else {
                                    R.string.debug_media_size_tuning_english
                                },
                            ),
                            modifier = Modifier.testTag("btn_home_media_size_sample_language"),
                            onClick = { shouldUseEnglishSamples = !shouldUseEnglishSamples },
                        )
                    }
                    LongFilenamePreview(
                        preferences = preferences,
                        sampleVideo = sampleVideo,
                        shouldUseEnglishSamples = shouldUseEnglishSamples,
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }
    }
}

@Composable
private fun MediaSizeSlider(
    title: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
        Text(text = title, style = MiuixTheme.textStyles.footnote1)
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth().testTag(testTag),
        )
    }
}

@Composable
private fun MediaTitleLineCountRow(
    lineCount: Int,
    onLineCountChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.debug_media_size_tuning_filename_lines),
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.footnote1,
        )
        for (lines in 1..3) {
            TextButton(
                text = pluralStringResource(R.plurals.debug_media_size_tuning_line_count, lines, lines),
                modifier = Modifier
                    .testTag("btn_home_media_title_lines_$lines")
                    .semantics { selected = lineCount == lines },
                onClick = { onLineCountChange(lines) },
                colors = if (lineCount == lines) {
                    ButtonDefaults.textButtonColorsPrimary()
                } else {
                    ButtonDefaults.textButtonColors()
                },
            )
        }
    }
}

@Composable
private fun LongFilenamePreview(
    preferences: ApplicationPreferences,
    sampleVideo: Video?,
    shouldUseEnglishSamples: Boolean,
) {
    val nameSeed = stringResource(
        if (shouldUseEnglishSamples) {
            R.string.debug_media_size_tuning_english_name
        } else {
            R.string.debug_media_size_tuning_chinese_name
        },
    )
    val video = remember(sampleVideo, nameSeed) {
        (sampleVideo ?: Video.sample).copy(
            nameWithExtension = longSampleName(nameSeed, ".mp4"),
            playbackPosition = 0,
            lastPlayedAt = null,
        )
    }
    val folder = remember(nameSeed, video) {
        val name = longSampleName(nameSeed)
        Folder(
            name = name,
            path = "/storage/emulated/0/Movies/$name",
            parentPath = "/storage/emulated/0/Movies",
            dateModified = 0,
            mediaList = listOf(video),
        )
    }
    val previewPreferences = remember(preferences, sampleVideo) {
        preferences.copy(shouldShowThumbnailField = preferences.shouldShowThumbnailField && sampleVideo != null)
    }
    Box(modifier = Modifier.testTag("preview_home_folder_long_name")) {
        FolderItem(
            folder = folder,
            isRecentlyPlayedFolder = false,
            preferences = previewPreferences,
            layoutMode = MediaLayoutMode.LIST,
            isEnabled = false,
        )
    }
    Box(modifier = Modifier.testTag("preview_home_video_long_name")) {
        VideoItem(
            video = video,
            isRecentlyPlayedVideo = false,
            preferences = previewPreferences,
            layoutMode = MediaLayoutMode.LIST,
            isEnabled = false,
        )
    }
}

// 文件名按 UTF-8 字节截断，保持在外部存储单级名称的 255 字节边界内。
private fun longSampleName(seed: String, extension: String = ""): String {
    val name = buildString {
        var remainingBytes = MAX_FILENAME_BYTES - extension.toByteArray(Charsets.UTF_8).size
        for (character in seed.repeat(MAX_FILENAME_BYTES)) {
            val bytes = character.toString().toByteArray(Charsets.UTF_8).size
            if (bytes > remainingBytes) break
            append(character)
            remainingBytes -= bytes
        }
    }
    return name + extension
}

private const val DEFAULT_FOLDER_ICON_SIZE_DP = 75
private const val MAX_FILENAME_BYTES = 255
private val FOLDER_ICON_SIZE_RANGE = 32f..96f
private val VIDEO_WIDTH_RANGE = 64f..180f
