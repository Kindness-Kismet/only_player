package one.only.player.feature.player.service.artwork

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.toBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.only.player.feature.player.R

internal class PlaybackArtworkLoader(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val scope: CoroutineScope,
    private val findMediaItem: suspend (String) -> Triple<Player, Int, MediaItem>?,
) {

    private val stateLock = Any()
    private var currentLoadJob: Job? = null
    private var currentTargetMediaId: String? = null

    fun defaultArtworkUri(): Uri = Uri.Builder().apply {
        val defaultArtwork = R.drawable.artwork_default
        scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        authority(context.resources.getResourcePackageName(defaultArtwork))
        appendPath(context.resources.getResourceTypeName(defaultArtwork))
        appendPath(context.resources.getResourceEntryName(defaultArtwork))
    }.build()

    // 仅异步加载当前播放项的 MediaSession 封面，500 项列表的并发解码与 Binder 替换只落在当前项。
    fun loadForItem(mediaItem: MediaItem?) {
        val targetItem = mediaItem ?: return
        if (targetItem.mediaMetadata.artworkData != null) return

        var jobToCancel: Job? = null
        var launchedJob: Job? = null
        synchronized(stateLock) {
            // 同一媒体项已在加载中时复用现有任务，起播与切项回调只触发一次解码。
            if (currentLoadJob?.isActive == true && currentTargetMediaId == targetItem.mediaId) return
            jobToCancel = currentLoadJob
            currentTargetMediaId = targetItem.mediaId
            val newJob = scope.launch(Dispatchers.IO) {
                try {
                    val artworkData = loadArtworkForUri(targetItem.mediaId.toUri()) ?: return@launch

                    withContext(Dispatchers.Main) {
                        val (player, index, currentMediaItem) = findMediaItem(targetItem.mediaId) ?: return@withContext
                        if (currentMediaItem.mediaMetadata.artworkData != null) return@withContext
                        val updatedMediaItem = currentMediaItem.buildUpon()
                            .setMediaMetadata(
                                currentMediaItem.mediaMetadata.buildUpon()
                                    .setArtworkUri(null)
                                    .setArtworkData(artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                                    .build(),
                            )
                            .build()
                        player.replaceMediaItem(index, updatedMediaItem)
                    }
                } finally {
                    synchronized(stateLock) {
                        if (currentLoadJob === launchedJob) {
                            currentLoadJob = null
                            currentTargetMediaId = null
                        }
                    }
                }
            }
            launchedJob = newJob
            currentLoadJob = newJob
        }
        jobToCancel?.cancel()
    }

    private suspend fun loadArtworkForUri(uri: Uri): ByteArray? = try {
        val result = imageLoader.execute(
            ImageRequest.Builder(context)
                .data(uri)
                .size(Size(MAX_ARTWORK_DIMENSION_PX, MAX_ARTWORK_DIMENSION_PX))
                .build(),
        )
        (result as? SuccessResult)?.image?.toBitmap()?.toByteArray()
    } catch (_: Exception) {
        null
    }

    private fun Bitmap.toByteArray(): ByteArray {
        val stream = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, ARTWORK_JPEG_QUALITY, stream)
        return stream.toByteArray()
    }

    private companion object {
        private const val MAX_ARTWORK_DIMENSION_PX = 512
        private const val ARTWORK_JPEG_QUALITY = 82
    }
}

private fun String.toUri(): Uri = Uri.parse(this)
