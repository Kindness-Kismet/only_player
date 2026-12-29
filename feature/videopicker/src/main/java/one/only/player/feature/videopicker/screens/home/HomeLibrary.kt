package one.only.player.feature.videopicker.screens.home

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.Playlist
import one.only.player.core.model.StoragePath
import one.only.player.core.model.Video
import one.only.player.core.ui.R
import one.only.player.core.ui.designsystem.AppIcons
import one.only.player.feature.videopicker.composables.rememberStorageRootLabels
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomeSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        modifier = modifier.semantics { heading() },
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        color = MiuixTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun NextArrow() {
    Icon(AppIcons.ArrowBack, null, Modifier.size(17.dp).rotate(180f), tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
}

@Composable
private fun ActionHeader(
    title: Int,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeSectionTitle(stringResource(title), Modifier.weight(1f))
        Text(stringResource(R.string.home_all), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        NextArrow()
    }
}

@Composable
private fun <T> LibraryRows(
    entries: List<T>,
    modifier: Modifier = Modifier,
    content: @Composable (Int, T) -> Unit,
) {
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer),
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) RowDivider()
            content(index, entry)
        }
    }
}

@Composable
internal fun ContinueWatching(
    videos: List<Video>,
    preferences: ApplicationPreferences,
    onPlay: (Video) -> Unit,
    onHistory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ActionHeader(R.string.home_continue_watching, "btn_home_history", onHistory)
        LibraryRows(videos, Modifier.testTag("home_continue")) { index, video ->
            ContinueRow(video, preferences, Modifier.testTag("home_continue_$index")) { onPlay(video) }
        }
    }
}

@Composable
private fun ContinueRow(
    video: Video,
    preferences: ApplicationPreferences,
    modifier: Modifier,
    onPlay: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val coverUri = video.uriString.takeIf { video.remoteInfo == null && preferences.shouldShowThumbnailField }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        VideoCover(coverUri, Modifier.width(92.dp).aspectRatio(1.65f)) {
            if (video.duration > 0 && preferences.shouldShowPlayedProgress) PlaybackProgress(video.playedPercentage)
        }
        Summary(video.displayName, continueDetails(video), Modifier.weight(1f))
        Box(
            modifier = Modifier.size(32.dp).background(colors.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Play, null, Modifier.size(18.dp), tint = colors.primary)
        }
    }
}

@Composable
private fun PlaybackProgress(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(Color.Black.copy(alpha = 0.24f)),
    ) {
        Spacer(
            Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .background(MiuixTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun RowDivider() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

@Composable
private fun Summary(
    title: String,
    detail: String,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = detail,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VideoCover(
    uri: String?,
    modifier: Modifier,
    overlay: @Composable () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier.clip(RoundedCornerShape(13.dp)).background(colors.primary.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcons.Movie, null, Modifier.size(28.dp), tint = colors.primary.copy(alpha = 0.65f))
        if (!uri.isNullOrBlank()) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(Modifier.align(Alignment.BottomEnd)) { overlay() }
    }
}

@Composable
private fun continueDetails(video: Video): String {
    val resolution = minOf(video.width, video.height)
    val source = when {
        video.remoteInfo != null -> stringResource(R.string.tab_cloud)
        resolution >= 2160 -> "4K"
        resolution > 0 -> "${resolution}p"
        else -> stringResource(R.string.tab_local)
    }
    val progress = when {
        video.duration > 0 -> {
            val remainingMs = video.duration - video.playbackPosition
            val minutes = (remainingMs + DateUtils.MINUTE_IN_MILLIS - 1) / DateUtils.MINUTE_IN_MILLIS
            stringResource(R.string.home_time_left, minutes)
        }
        video.playbackPosition > 0 -> stringResource(
            R.string.history_played_position,
            DateUtils.formatElapsedTime(video.playbackPosition / DateUtils.SECOND_IN_MILLIS),
        )
        else -> return source
    }
    return stringResource(R.string.home_details, source, progress)
}

@Composable
internal fun HomePlaylists(
    playlists: List<Playlist>,
    shouldShowThumbnails: Boolean,
    onOpen: (Long) -> Unit,
    onManage: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ActionHeader(R.string.home_playlists, "btn_home_playlists", onManage)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            playlists.forEach { playlist ->
                PlaylistCard(playlist, shouldShowThumbnails, Modifier.weight(1f), onOpen)
            }
            if (playlists.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    shouldShowThumbnails: Boolean,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
) {
    Column(
        modifier = modifier
            .testTag("home_playlist_${playlist.id}")
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpen(playlist.id) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VideoCover(playlist.coverUri.takeIf { shouldShowThumbnails }, Modifier.fillMaxWidth().aspectRatio(1.8f)) {
            Row(
                modifier = Modifier
                    .padding(7.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(AppIcons.PlaylistPlay, null, Modifier.size(14.dp), tint = Color.White)
                Text(playlist.itemCount.toString(), color = Color.White, fontSize = 11.sp)
            }
        }
        Text(
            text = playlist.title,
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RecentFolders(
    folders: List<RecentFolder>,
    onOpen: (StoragePath) -> Unit,
    onLocal: () -> Unit,
) {
    val roots = rememberStorageRootLabels()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ActionHeader(R.string.home_recent_folders, "btn_home_folders", onLocal)
        LibraryRows(folders) { index, folder ->
            val label = roots[folder.path] ?: folder.path.name
            FolderRow(label, folder, Modifier.testTag("home_folder_$index")) { onOpen(folder.path) }
        }
    }
}

@Composable
private fun FolderRow(
    label: String,
    folder: RecentFolder,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(AppIcons.Folder, null, Modifier.size(36.dp), tint = MiuixTheme.colorScheme.primary)
        val count = pluralStringResource(R.plurals.home_video_count, folder.count, folder.count)
        val detail = if (folder.modifiedMs > 0) {
            val date = DateUtils.getRelativeTimeSpanString(folder.modifiedMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            stringResource(R.string.home_details, count, date)
        } else {
            count
        }
        Summary(label, detail, Modifier.weight(1f))
        NextArrow()
    }
}

@Composable
internal fun EmptyHome(onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.home_empty), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(
            text = stringResource(R.string.home_empty_hint),
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
        TextButton(
            text = stringResource(R.string.home_open_video),
            colors = ButtonDefaults.textButtonColorsPrimary(),
            modifier = Modifier.testTag("btn_home_open_video"),
            onClick = onOpen,
        )
    }
}
