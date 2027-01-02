package one.only.player.feature.videopicker.composables

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import one.only.player.core.model.RemoteFile
import one.only.player.core.ui.designsystem.AppIcons
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun RemoteThumbnailView(
    file: RemoteFile,
    thumbnailUri: Uri?,
    shouldShowThumbnail: Boolean,
    canLoadThumbnail: Boolean,
    modifier: Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    aspectRatio: Float = 16f / 10f,
) {
    val context = LocalContext.current
    val cacheKey = thumbnailUri?.let(file::remoteThumbnailCacheKey)
    var hasLoadedThumbnail by remember(cacheKey) { mutableStateOf(false) }
    var hasThumbnailError by remember(cacheKey) { mutableStateOf(false) }
    val request = remember(context, thumbnailUri, cacheKey) {
        ImageRequest.Builder(context)
            .data(thumbnailUri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .testTag("remote_thumbnail_${thumbnailUri?.scheme ?: "none"}")
            .aspectRatio(aspectRatio),
    ) {
        if (!shouldShowThumbnail || !hasLoadedThumbnail) {
            MiuixIcon(
                imageVector = AppIcons.Video,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(0.5f),
            )
        }
        // 滚动时保留已加载的图片，未完成的请求只在条目可见且停止滚动时执行。
        if (shouldShowThumbnail && thumbnailUri != null && (canLoadThumbnail || hasLoadedThumbnail)) {
            AsyncImage(
                model = request,
                contentDescription = null,
                onSuccess = {
                    hasLoadedThumbnail = true
                    hasThumbnailError = false
                },
                onError = { hasThumbnailError = true },
                alignment = Alignment.Center,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(
                        when {
                            hasLoadedThumbnail -> "remote_thumbnail_loaded"
                            hasThumbnailError -> "remote_thumbnail_error"
                            else -> "remote_thumbnail_loading"
                        },
                    ),
            )
        }
    }
}

private fun RemoteFile.remoteThumbnailCacheKey(thumbnailUri: Uri): String = "$thumbnailUri#remoteSize=$size#remoteType=$contentType"
