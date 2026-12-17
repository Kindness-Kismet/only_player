package one.only.player.feature.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import one.only.player.core.common.Logger
import one.only.player.core.model.DecoderPriority

private const val TAG = "AmbienceBackground"
private const val AMBIENCE_FRAME_CAPTURE_MAX_SIZE = 240
private const val AMBIENCE_FRAME_CAPTURE_PLAYING_INTERVAL_MS = 300L
private const val AMBIENCE_FRAME_CAPTURE_PAUSED_INTERVAL_MS = 1_000L
private const val AMBIENCE_FRAME_CAPTURE_BUFFERING_RETRY_MS = 250L
private const val AMBIENCE_FRAME_CAPTURE_MEDIA_TRANSITION_DELAY_MS = 350L
private const val AMBIENCE_FRAME_CAPTURE_SEEK_RESUME_DELAY_MS = 350L
private const val AMBIENCE_FRAME_NEAR_BLACK_CONFIRM_COUNT = 10
private const val AMBIENCE_FRAME_NEAR_BLACK_AVERAGE_LUMA = 6f
private const val AMBIENCE_FRAME_NEAR_BLACK_MAX_LUMA = 18f
private const val AMBIENCE_SURFACE_COLOR_REFRESH_DELAY_MS = 150L
private const val AMBIENCE_VISIBLE_ALPHA_THRESHOLD = 16

@Composable
internal fun AmbienceBackground(
    player: Player,
    mediaKey: String?,
    videoOutputGeneration: Long,
    decoderPriority: DecoderPriority,
    shouldApplyVideoFilters: Boolean,
    videoViewRect: AndroidRect?,
    hasRenderedFirstFrame: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isSeeking: Boolean,
    positionMsProvider: () -> Long,
    cachedFrameBitmap: Bitmap?,
    onFrameCaptured: (String?, Bitmap) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val rootView = view.rootView
    val window = remember(context) { context.findActivity()?.window }
    val captureRect = remember(videoViewRect, rootView.width, rootView.height) {
        videoViewRect?.coerceToWindowBounds(rootView)
    }
    val currentCaptureRect = rememberUpdatedState(captureRect)
    val currentIsBuffering = rememberUpdatedState(isBuffering)
    val currentIsPlaying = rememberUpdatedState(isPlaying)
    val currentPositionMsProvider = rememberUpdatedState(positionMsProvider)
    var shouldPauseForSeek by remember { mutableStateOf(isSeeking) }
    val currentShouldPauseForSeek = rememberUpdatedState(shouldPauseForSeek)
    var shouldUseBt709ColorSpace by remember(player, mediaKey) { mutableStateOf(false) }
    val currentShouldUseBt709ColorSpace = rememberUpdatedState(shouldUseBt709ColorSpace)
    var frameBitmap by remember(mediaKey) { mutableStateOf(cachedFrameBitmap) }
    val cachedRenderViewRef = remember(rootView) { WeakReference<View>(null) }
    var renderViewRef by remember(rootView) { mutableStateOf(cachedRenderViewRef) }

    LaunchedEffect(
        player,
        mediaKey,
        hasRenderedFirstFrame,
        videoOutputGeneration,
        decoderPriority,
        shouldApplyVideoFilters,
    ) {
        val controller = player as? MediaController
        shouldUseBt709ColorSpace = controller.shouldUseBt709ForSurfacePixelCopy()
        // 滤镜预览存在防抖与轨道重选延迟，稍后复查实际直出状态
        delay(AMBIENCE_SURFACE_COLOR_REFRESH_DELAY_MS)
        shouldUseBt709ColorSpace = controller.shouldUseBt709ForSurfacePixelCopy()
    }

    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            shouldPauseForSeek = true
            return@LaunchedEffect
        }
        if (!shouldPauseForSeek) return@LaunchedEffect

        delay(AMBIENCE_FRAME_CAPTURE_SEEK_RESUME_DELAY_MS)
        shouldPauseForSeek = false
    }

    DisposableEffect(mediaKey) {
        Logger.info(TAG, "Ambience background mounted media=$mediaKey")
        onDispose {
            Logger.info(TAG, "Ambience background disposed media=$mediaKey hasImage=${frameBitmap != null}")
        }
    }

    LaunchedEffect(mediaKey, rootView, window, hasRenderedFirstFrame) {
        Logger.info(
            TAG,
            "Ambience capture effect start media=$mediaKey rect=${captureRect?.ambienceDebugString()} hasFrame=$hasRenderedFirstFrame playing=${currentIsPlaying.value} buffering=${currentIsBuffering.value} hasImage=${frameBitmap != null} root=${rootView.width}x${rootView.height}",
        )
        if (!hasRenderedFirstFrame) {
            Logger.info(
                TAG,
                "Ambience capture delayed for media transition media=$mediaKey window=${window != null} rect=${captureRect?.ambienceDebugString()} keepImage=${frameBitmap != null}",
            )
            delay(AMBIENCE_FRAME_CAPTURE_MEDIA_TRANSITION_DELAY_MS)
        }

        var captureCount = 0
        var consecutiveNearBlackFrameCount = 0
        var isDisplayedFrameNearBlack = false
        var lastCapturedPositionMs = C.TIME_UNSET
        var lastCapturedRenderViewId = 0
        var didLogBuffering = false
        var didLogNearBlackFrame = false
        var didLogWaitingForRect = false
        var shouldLogNextSuccess = true
        while (true) {
            val sourceRect = currentCaptureRect.value
            if (sourceRect == null) {
                if (!didLogWaitingForRect) {
                    Logger.info(
                        TAG,
                        "Ambience capture waiting media=$mediaKey window=${window != null} rect=null hasFrame=$hasRenderedFirstFrame keepImage=${frameBitmap != null}",
                    )
                }
                didLogWaitingForRect = true
                delay(AMBIENCE_FRAME_CAPTURE_BUFFERING_RETRY_MS)
                continue
            }

            didLogWaitingForRect = false
            val resolvedRenderView = renderViewRef.get()?.takeIf { it.isAttachedToWindow && it.isShown }
                ?: rootView.findPlayerVideoRenderView()?.also { renderViewRef = WeakReference(it) }
            val resolvedRenderViewId = System.identityHashCode(resolvedRenderView)
            val currentPositionMs = currentPositionMsProvider.value()
            if (
                !currentIsPlaying.value &&
                frameBitmap != null &&
                !isDisplayedFrameNearBlack &&
                currentPositionMs == lastCapturedPositionMs &&
                resolvedRenderViewId == lastCapturedRenderViewId
            ) {
                delay(AMBIENCE_FRAME_CAPTURE_PAUSED_INTERVAL_MS)
                continue
            }
            if (currentIsBuffering.value || currentShouldPauseForSeek.value) {
                if (!didLogBuffering) {
                    val reason = if (currentShouldPauseForSeek.value) "seek" else "buffering"
                    Logger.info(
                        TAG,
                        "Ambience capture paused for $reason media=$mediaKey rect=${sourceRect.ambienceDebugString()} positionMs=$currentPositionMs keepImage=${frameBitmap != null}",
                    )
                }
                didLogBuffering = true
                shouldLogNextSuccess = true
                delay(AMBIENCE_FRAME_CAPTURE_BUFFERING_RETRY_MS)
                continue
            }

            didLogBuffering = false
            captureCount++
            when (
                val result = capturePlayerFrame(
                    renderView = resolvedRenderView,
                    window = window,
                    sourceRect = sourceRect,
                    shouldUseBt709ColorSpace = currentShouldUseBt709ColorSpace.value,
                )
            ) {
                is AmbienceFrameCaptureResult.Success -> {
                    val isNearBlackFrame = result.luma.isNearBlackAmbienceFrame()
                    val shouldUpdateFrame = when {
                        !isNearBlackFrame -> {
                            consecutiveNearBlackFrameCount = 0
                            isDisplayedFrameNearBlack = false
                            true
                        }

                        isDisplayedFrameNearBlack -> false
                        else -> {
                            consecutiveNearBlackFrameCount++
                            consecutiveNearBlackFrameCount >= AMBIENCE_FRAME_NEAR_BLACK_CONFIRM_COUNT
                        }
                    }

                    if (shouldUpdateFrame) {
                        lastCapturedPositionMs = currentPositionMs
                        lastCapturedRenderViewId = resolvedRenderViewId
                        didLogNearBlackFrame = false
                        frameBitmap = result.bitmap
                        onFrameCaptured(mediaKey, result.bitmap)
                        isDisplayedFrameNearBlack = isNearBlackFrame
                        if (isNearBlackFrame) {
                            Logger.info(
                                TAG,
                                "Ambience capture accepted stable near-black frame media=$mediaKey count=$captureCount nearBlackCount=$consecutiveNearBlackFrameCount rect=${sourceRect.ambienceDebugString()} positionMs=${currentPositionMsProvider.value()}",
                            )
                        } else if (shouldLogNextSuccess || captureCount % 10 == 0) {
                            Logger.info(
                                TAG,
                                "Ambience capture success media=$mediaKey count=$captureCount source=${result.sourceDebug} rect=${sourceRect.ambienceDebugString()} capture=${result.size.width}x${result.size.height} avgLuma=${result.luma.average} maxLuma=${result.luma.max} visible=${result.luma.visiblePixelCount} positionMs=${currentPositionMsProvider.value()}",
                            )
                        }
                    } else {
                        result.bitmap.recycle()
                        if (isNearBlackFrame && !isDisplayedFrameNearBlack && !didLogNearBlackFrame) {
                            Logger.info(
                                TAG,
                                "Ambience capture skipped media=$mediaKey count=$captureCount reason=unconfirmed_near_black_frame nearBlackCount=$consecutiveNearBlackFrameCount rect=${sourceRect.ambienceDebugString()} positionMs=${currentPositionMsProvider.value()} keepImage=${frameBitmap != null}",
                            )
                        }
                    }
                    if (isNearBlackFrame && !isDisplayedFrameNearBlack) didLogNearBlackFrame = true
                    shouldLogNextSuccess = !shouldUpdateFrame
                }

                is AmbienceFrameCaptureResult.Failure -> {
                    if (!isDisplayedFrameNearBlack) consecutiveNearBlackFrameCount = 0
                    didLogNearBlackFrame = false
                    shouldLogNextSuccess = true
                    Logger.info(
                        TAG,
                        "Ambience capture skipped media=$mediaKey count=$captureCount reason=${result.reason} source=${result.sourceDebug} pixelCopy=${result.pixelCopyResult} rect=${sourceRect.ambienceDebugString()} positionMs=${currentPositionMsProvider.value()} keepImage=${frameBitmap != null}",
                    )
                }
            }
            delay(
                if (currentIsPlaying.value) {
                    AMBIENCE_FRAME_CAPTURE_PLAYING_INTERVAL_MS
                } else {
                    AMBIENCE_FRAME_CAPTURE_PAUSED_INTERVAL_MS
                },
            )
        }
    }

    frameBitmap?.let { currentFrameBitmap ->
        Image(
            bitmap = currentFrameBitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxSize()
                .blur(48.dp),
            alpha = 0.9f,
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f)),
    )
}

internal fun Player.canUseTextureViewForAmbience(): Boolean {
    if (currentMediaItem?.localConfiguration?.drmConfiguration != null) return false

    val videoFormat = currentTracks.groups
        .firstOrNull { it.type == C.TRACK_TYPE_VIDEO }
        ?.getTrackFormat(0)
        ?: return false
    if (videoFormat.drmInitData != null) return false

    val colorTransfer = videoFormat.colorInfo?.colorTransfer
    return colorTransfer != C.COLOR_TRANSFER_ST2084 && colorTransfer != C.COLOR_TRANSFER_HLG
}

internal fun Player.currentAmbienceMediaKey(): String {
    val mediaItem = currentMediaItem
    val uri = mediaItem?.localConfiguration?.uri ?: mediaItem?.requestMetadata?.mediaUri
    return "$currentMediaItemIndex:${mediaItem?.mediaId}:$uri"
}

private val ambiencePixelCopyHandler: Handler by lazy {
    val thread = HandlerThread("AmbiencePixelCopy").apply {
        isDaemon = true
        start()
    }
    Handler(thread.looper)
}

private suspend fun capturePlayerFrame(
    renderView: View?,
    window: Window?,
    sourceRect: AndroidRect,
    shouldUseBt709ColorSpace: Boolean,
): AmbienceFrameCaptureResult = when (renderView) {
    is SurfaceView -> captureSurfaceViewFrame(
        surfaceView = renderView,
        shouldUseBt709ColorSpace = shouldUseBt709ColorSpace,
    )
    is TextureView -> captureTextureViewFrame(renderView)
    null ->
        window
            ?.let { captureWindowFrame(window = it, sourceRect = sourceRect) }
            ?: AmbienceFrameCaptureResult.Failure(
                reason = "render_view_missing",
                sourceDebug = "window_missing",
            )
    else -> AmbienceFrameCaptureResult.Failure(
        reason = "unsupported_render_view",
        sourceDebug = renderView.ambienceDebugString(),
    )
}

private suspend fun captureSurfaceViewFrame(
    surfaceView: SurfaceView,
    shouldUseBt709ColorSpace: Boolean,
): AmbienceFrameCaptureResult = suspendCancellableCoroutine { continuation ->
    val sourceDebug = surfaceView.ambienceDebugString()
    if (!surfaceView.canCaptureAmbienceFrame()) {
        continuation.resume(
            AmbienceFrameCaptureResult.Failure(
                reason = "render_view_not_ready",
                sourceDebug = sourceDebug,
            ),
        )
        return@suspendCancellableCoroutine
    }

    val captureSize = surfaceView.ambienceCaptureSize() ?: run {
        continuation.resume(
            AmbienceFrameCaptureResult.Failure(
                reason = "invalid_render_view_size",
                sourceDebug = sourceDebug,
            ),
        )
        return@suspendCancellableCoroutine
    }
    val bitmap = createSurfacePixelCopyBitmap(
        width = captureSize.width,
        height = captureSize.height,
        shouldUseBt709ColorSpace = shouldUseBt709ColorSpace,
    )

    try {
        PixelCopy.request(
            surfaceView,
            bitmap,
            { result ->
                when (result) {
                    PixelCopy.SUCCESS -> {
                        bitmap.finalizeSurfacePixelCopyColorSpace(shouldUseBt709ColorSpace)
                        val captureResult = bitmap.toAmbienceCaptureResult(
                            sourceDebug = sourceDebug,
                            captureSize = captureSize,
                        )
                        if (continuation.isActive) {
                            continuation.resume(captureResult)
                        } else {
                            bitmap.recycle()
                        }
                    }

                    else -> {
                        bitmap.recycle()
                        if (continuation.isActive) {
                            continuation.resume(
                                AmbienceFrameCaptureResult.Failure(
                                    reason = "pixel_copy_failed",
                                    pixelCopyResult = result,
                                    sourceDebug = sourceDebug,
                                ),
                            )
                        }
                    }
                }
            },
            ambiencePixelCopyHandler,
        )
    } catch (exception: IllegalArgumentException) {
        bitmap.recycle()
        if (continuation.isActive) {
            continuation.resume(
                AmbienceFrameCaptureResult.Failure(
                    reason = "pixel_copy_exception:${exception.javaClass.simpleName}",
                    sourceDebug = sourceDebug,
                ),
            )
        }
    }
}

private fun captureTextureViewFrame(
    textureView: TextureView,
): AmbienceFrameCaptureResult {
    val sourceDebug = textureView.ambienceDebugString()
    if (!textureView.canCaptureAmbienceFrame()) {
        return AmbienceFrameCaptureResult.Failure(
            reason = "render_view_not_ready",
            sourceDebug = sourceDebug,
        )
    }
    if (!textureView.isAvailable) {
        return AmbienceFrameCaptureResult.Failure(
            reason = "texture_not_available",
            sourceDebug = sourceDebug,
        )
    }

    val captureSize = textureView.ambienceCaptureSize()
        ?: return AmbienceFrameCaptureResult.Failure(
            reason = "invalid_render_view_size",
            sourceDebug = sourceDebug,
        )
    val bitmap = Bitmap.createBitmap(
        captureSize.width,
        captureSize.height,
        Bitmap.Config.ARGB_8888,
    )
    textureView.getBitmap(bitmap)

    return bitmap.toAmbienceCaptureResult(
        sourceDebug = sourceDebug,
        captureSize = captureSize,
    )
}

private suspend fun captureWindowFrame(
    window: Window,
    sourceRect: AndroidRect,
): AmbienceFrameCaptureResult = suspendCancellableCoroutine { continuation ->
    val sourceDebug = "Window:${sourceRect.ambienceDebugString()}"
    val captureSize = sourceRect.ambienceCaptureSize() ?: run {
        continuation.resume(
            AmbienceFrameCaptureResult.Failure(
                reason = "invalid_source_rect",
                sourceDebug = sourceDebug,
            ),
        )
        return@suspendCancellableCoroutine
    }
    val bitmap = Bitmap.createBitmap(
        captureSize.width,
        captureSize.height,
        Bitmap.Config.ARGB_8888,
    )

    try {
        PixelCopy.request(
            window,
            sourceRect,
            bitmap,
            { result ->
                when (result) {
                    PixelCopy.SUCCESS -> {
                        val captureResult = bitmap.toAmbienceCaptureResult(
                            sourceDebug = sourceDebug,
                            captureSize = captureSize,
                        )
                        if (continuation.isActive) {
                            continuation.resume(captureResult)
                        } else {
                            bitmap.recycle()
                        }
                    }

                    else -> {
                        bitmap.recycle()
                        if (continuation.isActive) {
                            continuation.resume(
                                AmbienceFrameCaptureResult.Failure(
                                    reason = "pixel_copy_failed",
                                    pixelCopyResult = result,
                                    sourceDebug = sourceDebug,
                                ),
                            )
                        }
                    }
                }
            },
            ambiencePixelCopyHandler,
        )
    } catch (exception: IllegalArgumentException) {
        bitmap.recycle()
        if (continuation.isActive) {
            continuation.resume(
                AmbienceFrameCaptureResult.Failure(
                    reason = "pixel_copy_exception:${exception.javaClass.simpleName}",
                    sourceDebug = sourceDebug,
                ),
            )
        }
    }
}

private sealed interface AmbienceFrameCaptureResult {
    data class Success(
        val bitmap: Bitmap,
        val size: AmbienceCaptureSize,
        val luma: AmbienceFrameLuma,
        val sourceDebug: String,
    ) : AmbienceFrameCaptureResult

    data class Failure(
        val reason: String,
        val sourceDebug: String,
        val pixelCopyResult: Int? = null,
    ) : AmbienceFrameCaptureResult
}

private data class AmbienceCaptureSize(
    val width: Int,
    val height: Int,
)

private data class AmbienceFrameLuma(
    val average: Float,
    val max: Float,
    val visiblePixelCount: Int,
)

private fun Bitmap.toAmbienceCaptureResult(
    sourceDebug: String,
    captureSize: AmbienceCaptureSize,
): AmbienceFrameCaptureResult {
    val luma = ambienceFrameLuma()
    return AmbienceFrameCaptureResult.Success(
        bitmap = this,
        size = captureSize,
        luma = luma,
        sourceDebug = sourceDebug,
    )
}

private fun View.findPlayerVideoRenderView(): View? {
    if (this is SurfaceView || this is TextureView) return this

    val viewGroup = this as? ViewGroup ?: return null
    for (index in 0 until viewGroup.childCount) {
        viewGroup.getChildAt(index).findPlayerVideoRenderView()?.let { return it }
    }
    return null
}

private fun View.canCaptureAmbienceFrame(): Boolean = isAttachedToWindow && isShown && width > 0 && height > 0

private fun View.ambienceCaptureSize(): AmbienceCaptureSize? = ambienceCaptureSize(
    sourceWidth = width,
    sourceHeight = height,
)

private fun AndroidRect.ambienceCaptureSize(): AmbienceCaptureSize? = ambienceCaptureSize(
    sourceWidth = width(),
    sourceHeight = height(),
)

private fun ambienceCaptureSize(
    sourceWidth: Int,
    sourceHeight: Int,
): AmbienceCaptureSize? {
    if (sourceWidth <= 0 || sourceHeight <= 0) return null

    val scale = (AMBIENCE_FRAME_CAPTURE_MAX_SIZE.toFloat() / maxOf(sourceWidth, sourceHeight)).coerceAtMost(1f)
    return AmbienceCaptureSize(
        width = (sourceWidth * scale).roundToInt().coerceAtLeast(1),
        height = (sourceHeight * scale).roundToInt().coerceAtLeast(1),
    )
}

private fun AndroidRect.ambienceDebugString(): String = "${width()}x${height()}@$left,$top"

private fun View.ambienceDebugString(): String = "${javaClass.simpleName}:${width}x$height@$left,$top shown=$isShown attached=$isAttachedToWindow"

private fun Bitmap.ambienceFrameLuma(): AmbienceFrameLuma {
    var visiblePixelCount = 0
    var totalLuma = 0f
    var maxLuma = 0f
    val pixels = IntArray(width)

    for (y in 0 until height) {
        getPixels(pixels, 0, width, 0, y, width, 1)
        for (pixel in pixels) {
            val alpha = pixel ushr 24
            if (alpha <= AMBIENCE_VISIBLE_ALPHA_THRESHOLD) continue

            val red = pixel shr 16 and 0xff
            val green = pixel shr 8 and 0xff
            val blue = pixel and 0xff
            val luma = red * 0.299f + green * 0.587f + blue * 0.114f

            visiblePixelCount++
            totalLuma += luma
            maxLuma = maxOf(maxLuma, luma)
        }
    }

    if (visiblePixelCount == 0) {
        return AmbienceFrameLuma(
            average = 0f,
            max = 0f,
            visiblePixelCount = 0,
        )
    }

    return AmbienceFrameLuma(
        average = totalLuma / visiblePixelCount,
        max = maxLuma,
        visiblePixelCount = visiblePixelCount,
    )
}

private fun AmbienceFrameLuma.isNearBlackAmbienceFrame(): Boolean = visiblePixelCount == 0 ||
    (average <= AMBIENCE_FRAME_NEAR_BLACK_AVERAGE_LUMA && max <= AMBIENCE_FRAME_NEAR_BLACK_MAX_LUMA)

private fun AndroidRect.coerceToWindowBounds(view: View): AndroidRect? {
    val windowWidth = view.width
    val windowHeight = view.height
    if (windowWidth <= 0 || windowHeight <= 0) return null

    val safeLeft = maxOf(left, 0)
    val safeTop = maxOf(top, 0)
    val safeRight = minOf(right, windowWidth)
    val safeBottom = minOf(bottom, windowHeight)
    if (safeRight <= safeLeft || safeBottom <= safeTop) return null

    return AndroidRect(safeLeft, safeTop, safeRight, safeBottom)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
