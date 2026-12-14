package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.MediaLayoutMode
import one.only.player.core.model.Video
import one.only.player.core.ui.R
import one.only.player.core.ui.components.CardListItem
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.core.ui.designsystem.components.AppIcon
import one.only.player.core.ui.designsystem.components.AppSurface
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextRole
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.core.ui.theme.OnlyPlayerTheme

internal val VideoThumbnailWidth = 120.dp
internal val SingleColumnCardShape = RoundedCornerShape(18.dp)
internal const val SINGLE_COLUMN_THUMBNAIL_ASPECT_RATIO = 16f / 9f
internal val SingleColumnCardHorizontalPadding = 8.dp
internal val SingleColumnCardVerticalPadding = 3.dp

@Composable
fun VideoItem(
    video: Video,
    isRecentlyPlayedVideo: Boolean,
    preferences: ApplicationPreferences,
    layoutMode: MediaLayoutMode = preferences.videoLayoutMode,
    isSingleColumn: Boolean = false,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    when {
        layoutMode == MediaLayoutMode.LIST -> VideoListItem(
            video = video,
            isRecentlyPlayedVideo = isRecentlyPlayedVideo,
            preferences = preferences,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
        isSingleColumn -> VideoSingleColumnCardItem(
            video = video,
            isRecentlyPlayedVideo = isRecentlyPlayedVideo,
            preferences = preferences,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
        else -> VideoGridItem(
            video = video,
            isRecentlyPlayedVideo = isRecentlyPlayedVideo,
            preferences = preferences,
            modifier = modifier,
            isSelected = isSelected,
            isEnabled = isEnabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

@Composable
private fun VideoListItem(
    video: Video,
    isRecentlyPlayedVideo: Boolean,
    preferences: ApplicationPreferences,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    CardListItem(
        modifier = modifier.testTag("item_video_${video.displayName}"),
        isSelected = false,
        isEnabled = isEnabled,
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(MediaItemContentPadding),
        onClick = onClick,
        onLongClick = onLongClick,
        leadingContent = {
            VideoThumbnail(
                video = video,
                preferences = preferences,
            )
        },
        trailingContent = {
            SelectionCheckIndicator(isSelected = isSelected)
        },
        content = {
            VideoName(
                text = if (preferences.shouldShowExtensionField) video.nameWithExtension else video.displayName,
                color = videoTitleColor(isRecentlyPlayedVideo, preferences),
            )
        },
        supportingContent = {
            MediaMetaText(parts = video.metaParts(preferences))
        },
    )
}

@Composable
private fun VideoGridItem(
    video: Video,
    isRecentlyPlayedVideo: Boolean,
    preferences: ApplicationPreferences,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    CardListItem(
        isGridItem = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("item_video_${video.displayName}"),
        isSelected = false,
        isEnabled = isEnabled,
        containerColor = Color.Transparent,
        contentPadding = PaddingValues(MediaItemContentPadding),
        onClick = onClick,
        onLongClick = onLongClick,
        trailingContent = {
            SelectionCheckIndicator(isSelected = isSelected)
        },
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VideoThumbnail(
                    video = video,
                    preferences = preferences,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VideoName(
                        text = if (preferences.shouldShowExtensionField) video.nameWithExtension else video.displayName,
                        color = videoTitleColor(isRecentlyPlayedVideo, preferences),
                        textAlign = TextAlign.Center,
                    )
                    MediaMetaText(
                        parts = video.metaParts(preferences),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoSingleColumnCardItem(
    video: Video,
    isRecentlyPlayedVideo: Boolean,
    preferences: ApplicationPreferences,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val colors = rememberAppColors()
    val interactionSource = remember { MutableInteractionSource() }
    val shouldHighlightRecent = isRecentlyPlayedVideo && preferences.shouldMarkLastPlayedMedia
    val borderStroke = if (isSelected) {
        BorderStroke(1.5.dp, colors.primary)
    } else {
        BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.14f))
    }
    val clickableModifier = if (isEnabled) {
        Modifier
            .clip(SingleColumnCardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
    } else {
        Modifier
    }

    // 单列大图使用独立卡片与更宽间距，缓解多张大图纵向紧贴的压迫感。
    AppSurface(
        shape = SingleColumnCardShape,
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = SingleColumnCardHorizontalPadding,
                vertical = SingleColumnCardVerticalPadding,
            )
            .testTag("item_video_${video.displayName}")
            .border(borderStroke, SingleColumnCardShape)
            .then(clickableModifier),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                VideoThumbnail(
                    video = video,
                    preferences = preferences,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RectangleShape,
                    aspectRatio = SINGLE_COLUMN_THUMBNAIL_ASPECT_RATIO,
                    badgePadding = 10.dp,
                    progressBarHeight = 3.dp,
                    progressTrackColor = Color.White.copy(alpha = 0.28f),
                )
                if (isSelected) {
                    SelectionCheckIndicator(
                        isSelected = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VideoName(
                        text = if (preferences.shouldShowExtensionField) video.nameWithExtension else video.displayName,
                        color = videoTitleColor(isRecentlyPlayedVideo, preferences),
                        textAlign = TextAlign.Start,
                    )
                    MediaMetaText(
                        parts = video.metaParts(preferences),
                        textAlign = TextAlign.Start,
                    )
                }
                if (shouldHighlightRecent) {
                    LastPlayedPillBadge()
                }
            }
        }
    }
}

@Composable
internal fun LastPlayedPillBadge(
    modifier: Modifier = Modifier,
) {
    val colors = rememberAppColors()
    AppText(
        text = stringResource(id = R.string.last_played_badge),
        role = AppTextRole.FOOTNOTE2,
        fontWeight = FontWeight.Medium,
        color = colors.primary,
        modifier = modifier
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun videoTitleColor(
    isRecentlyPlayedVideo: Boolean,
    preferences: ApplicationPreferences,
): Color = if (isRecentlyPlayedVideo && preferences.shouldMarkLastPlayedMedia) {
    rememberAppColors().primary
} else {
    rememberAppColors().onSurface
}

@Composable
internal fun VideoThumbnail(
    video: Video,
    preferences: ApplicationPreferences,
    modifier: Modifier = Modifier.width(VideoThumbnailWidth),
    shape: Shape = RoundedCornerShape(8.dp),
    aspectRatio: Float = 16f / 10f,
    badgePadding: Dp = 5.dp,
    progressBarHeight: Dp = 4.dp,
    progressTrackColor: Color? = null,
) {
    val context = LocalContext.current
    val colors = rememberAppColors()
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .aspectRatio(aspectRatio)
            .testTag("thumbnail_video"),
    ) {
        AppIcon(
            imageVector = AppIcons.Video,
            contentDescription = null,
            tint = colors.onSurfaceContainerVariant,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize(0.5f),
        )
        if (preferences.shouldShowThumbnailField) {
            val imageRequest = remember(context, video.uriString) {
                ImageRequest.Builder(context)
                    .data(video.uriString)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                alignment = Alignment.Center,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (preferences.shouldShowDurationField) {
            ThumbnailBadge(
                text = video.formattedDuration,
                modifier = Modifier
                    .padding(badgePadding)
                    .align(Alignment.BottomEnd),
            )
        }

        if (preferences.shouldShowPlayedProgress && video.playedPercentage > 0) {
            Box(
                modifier = Modifier
                    .height(progressBarHeight)
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(progressTrackColor ?: colors.secondaryContainer),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(video.playedPercentage)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.primary),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
fun VideoItemRecentlyPlayedPreview() {
    OnlyPlayerTheme {
        AppSurface {
            VideoListItem(
                video = Video.sample,
                preferences = ApplicationPreferences(),
                isRecentlyPlayedVideo = true,
            )
        }
    }
}

@PreviewLightDark
@Composable
fun VideoItemPreview() {
    OnlyPlayerTheme {
        AppSurface {
            VideoListItem(
                video = Video.sample,
                preferences = ApplicationPreferences(),
                isRecentlyPlayedVideo = false,
            )
        }
    }
}

@PreviewLightDark
@Composable
fun VideoGridItemPreview() {
    OnlyPlayerTheme {
        VideoGridItem(
            video = Video.sample,
            preferences = ApplicationPreferences(),
            isRecentlyPlayedVideo = true,
        )
    }
}

@PreviewLightDark
@Composable
fun VideoSingleColumnCardPreview() {
    OnlyPlayerTheme {
        AppSurface {
            VideoSingleColumnCardItem(
                video = Video.sample,
                preferences = ApplicationPreferences(),
                isRecentlyPlayedVideo = true,
            )
        }
    }
}
