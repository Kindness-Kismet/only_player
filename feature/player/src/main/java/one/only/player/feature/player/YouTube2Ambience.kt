package one.only.player.feature.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import one.only.player.core.common.Logger
import one.only.player.core.model.DecoderPriority

private const val TAG = "YouTube2Ambience"
private const val AMBIENCE_SAMPLE_MAX_SIZE = 48
private const val AMBIENCE_CAPTURE_PLAYING_INTERVAL_MS = 300L
private const val AMBIENCE_CAPTURE_PAUSED_INTERVAL_MS = 1_000L
private const val AMBIENCE_CAPTURE_RETRY_MS = 250L
private const val AMBIENCE_MEDIA_TRANSITION_DELAY_MS = 350L
private const val AMBIENCE_SEEK_RESUME_DELAY_MS = 350L
private const val AMBIENCE_NEAR_BLACK_CONFIRM_COUNT = 10
private const val AMBIENCE_NEAR_BLACK_AVG_LUMA = 6f
private const val AMBIENCE_NEAR_BLACK_MAX_LUMA = 18f
private const val AMBIENCE_SURFACE_COLOR_REFRESH_DELAY_MS = 150L
private const val AMBIENCE_VISIBLE_ALPHA_THRESHOLD = 16
private const val AMBIENCE_COLOR_ANIMATION_MS = 320

private const val YOUTUBE2_SAT_BOOST = 1.3f
private const val YOUTUBE2_INTENSITY = 0.30f
private const val YOUTUBE2_FADE_CURVE = 2.5f
private const val YOUTUBE2_MAX_DIST = 2.4f
private const val YOUTUBE2_MIN_VISIBILITY = 0.0015f

internal data class YouTube2AmbientPalette(
    val topLeft: Color = Color.Black,
    val topRight: Color = Color.Black,
    val bottomLeft: Color = Color.Black,
    val bottomRight: Color = Color.Black,
)

private data class AmbientViewportGeometry(
    val scaleX: Float,
    val scaleY: Float,
    val centerX: Float,
    val centerY: Float,
    val hasBars: Boolean,
)

@Composable
internal fun YouTube2AmbienceBackground(
    player: Player,
    mediaKey: String?,
    videoOutputGeneration: Long,
    decoderPriority: DecoderPriority,
    shouldApplyVideoFilters: Boolean,
    containerBounds: AndroidRect?,
    videoViewRect: AndroidRect?,
    hasRenderedFirstFrame: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isSeeking: Boolean,
    positionMsProvider: () -> Long,
    cachedPalette: YouTube2AmbientPalette?,
    onPaletteCaptured: (String?, YouTube2AmbientPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val rootView = view.rootView
    val window = remember(context) { context.findActivity()?.window }
    val captureRect = remember(videoViewRect, rootView.width, rootView.height) {
        videoViewRect?.coerceToWindowBounds(rootView)
    }
    val geometry = remember(containerBounds, videoViewRect) {
        calculateAmbientGeometry(containerBounds, videoViewRect)
    }

    val currentCaptureRect = rememberUpdatedState(captureRect)
    val currentHasBars = rememberUpdatedState(geometry?.hasBars ?: false)
    val currentIsBuffering = rememberUpdatedState(isBuffering)
    val currentIsPlaying = rememberUpdatedState(isPlaying)
    val currentPositionMsProvider = rememberUpdatedState(positionMsProvider)
    var shouldPauseForSeek by remember { mutableStateOf(isSeeking) }
    val currentShouldPauseForSeek = rememberUpdatedState(shouldPauseForSeek)
    var shouldUseBt709ColorSpace by remember(player, mediaKey) { mutableStateOf(false) }
    val currentShouldUseBt709ColorSpace = rememberUpdatedState(shouldUseBt709ColorSpace)
    var palette by remember(mediaKey) { mutableStateOf(cachedPalette) }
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
        delay(AMBIENCE_SURFACE_COLOR_REFRESH_DELAY_MS)
        shouldUseBt709ColorSpace = controller.shouldUseBt709ForSurfacePixelCopy()
    }

    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            shouldPauseForSeek = true
            return@LaunchedEffect
        }
        if (!shouldPauseForSeek) return@LaunchedEffect

        delay(AMBIENCE_SEEK_RESUME_DELAY_MS)
        shouldPauseForSeek = false
    }

    DisposableEffect(mediaKey) {
        Logger.info(TAG, "YouTube 2 ambience mounted media=$mediaKey")
        onDispose {
            Logger.info(TAG, "YouTube 2 ambience disposed media=$mediaKey hasPalette=${palette != null}")
        }
    }

    LaunchedEffect(mediaKey, rootView, window, hasRenderedFirstFrame) {
        if (!hasRenderedFirstFrame) {
            delay(AMBIENCE_MEDIA_TRANSITION_DELAY_MS)
        }

        var consecutiveNearBlackCount = 0
        var isDisplayedNearBlack = false
        var lastCapturedPositionMs = C.TIME_UNSET
        var lastCapturedRenderViewId = 0

        while (true) {
            val sourceRect = currentCaptureRect.value
            if (sourceRect == null || !currentHasBars.value) {
                delay(AMBIENCE_CAPTURE_RETRY_MS)
                continue
            }

            val resolvedRenderView = renderViewRef.get()?.takeIf { it.isAttachedToWindow && it.isShown }
                ?: rootView.findPlayerVideoRenderView()?.also { renderViewRef = WeakReference(it) }
            val resolvedRenderViewId = System.identityHashCode(resolvedRenderView)
            val currentPositionMs = currentPositionMsProvider.value()
            if (
                !currentIsPlaying.value &&
                palette != null &&
                !isDisplayedNearBlack &&
                currentPositionMs == lastCapturedPositionMs &&
                resolvedRenderViewId == lastCapturedRenderViewId
            ) {
                delay(AMBIENCE_CAPTURE_PAUSED_INTERVAL_MS)
                continue
            }
            if (currentIsBuffering.value || currentShouldPauseForSeek.value) {
                delay(AMBIENCE_CAPTURE_RETRY_MS)
                continue
            }

            when (
                val result = captureQuadrantPalette(
                    renderView = resolvedRenderView,
                    window = window,
                    sourceRect = sourceRect,
                    shouldUseBt709ColorSpace = currentShouldUseBt709ColorSpace.value,
                )
            ) {
                is QuadrantSampleResult.Success -> {
                    val isNearBlack = result.luma.isNearBlackAmbienceFrame()
                    val shouldUpdate = when {
                        !isNearBlack -> {
                            consecutiveNearBlackCount = 0
                            isDisplayedNearBlack = false
                            true
                        }
                        isDisplayedNearBlack -> false
                        else -> {
                            consecutiveNearBlackCount++
                            consecutiveNearBlackCount >= AMBIENCE_NEAR_BLACK_CONFIRM_COUNT
                        }
                    }

                    if (shouldUpdate) {
                        lastCapturedPositionMs = currentPositionMs
                        lastCapturedRenderViewId = resolvedRenderViewId
                        palette = result.palette
                        onPaletteCaptured(mediaKey, result.palette)
                        isDisplayedNearBlack = isNearBlack
                    }
                }

                is QuadrantSampleResult.Failure -> {
                    if (!isDisplayedNearBlack) consecutiveNearBlackCount = 0
                }
            }

            delay(
                if (currentIsPlaying.value) {
                    AMBIENCE_CAPTURE_PLAYING_INTERVAL_MS
                } else {
                    AMBIENCE_CAPTURE_PAUSED_INTERVAL_MS
                },
            )
        }
    }

    val activePalette = palette ?: return
    val activeGeometry = geometry ?: return
    if (!activeGeometry.hasBars) return

    val animatedTopLeft by animateColorAsState(
        targetValue = activePalette.topLeft,
        animationSpec = tween(durationMillis = AMBIENCE_COLOR_ANIMATION_MS, easing = LinearEasing),
        label = "yt2_tl",
    )
    val animatedTopRight by animateColorAsState(
        targetValue = activePalette.topRight,
        animationSpec = tween(durationMillis = AMBIENCE_COLOR_ANIMATION_MS, easing = LinearEasing),
        label = "yt2_tr",
    )
    val animatedBottomLeft by animateColorAsState(
        targetValue = activePalette.bottomLeft,
        animationSpec = tween(durationMillis = AMBIENCE_COLOR_ANIMATION_MS, easing = LinearEasing),
        label = "yt2_bl",
    )
    val animatedBottomRight by animateColorAsState(
        targetValue = activePalette.bottomRight,
        animationSpec = tween(durationMillis = AMBIENCE_COLOR_ANIMATION_MS, easing = LinearEasing),
        label = "yt2_br",
    )
    val smoothPalette = YouTube2AmbientPalette(
        topLeft = animatedTopLeft,
        topRight = animatedTopRight,
        bottomLeft = animatedBottomLeft,
        bottomRight = animatedBottomRight,
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        YouTube2RuntimeShaderBackdrop(
            geometry = activeGeometry,
            palette = smoothPalette,
            modifier = modifier,
        )
    } else {
        YouTube2SoftwareBackdrop(
            geometry = activeGeometry,
            palette = smoothPalette,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun YouTube2RuntimeShaderBackdrop(
    geometry: AmbientViewportGeometry,
    palette: YouTube2AmbientPalette,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(YOUTUBE2_AGSL_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uScale", geometry.scaleX, geometry.scaleY)
        shader.setFloatUniform("uCenter", geometry.centerX, geometry.centerY)
        shader.setFloatUniform("uColTl", palette.topLeft.red, palette.topLeft.green, palette.topLeft.blue)
        shader.setFloatUniform("uColTr", palette.topRight.red, palette.topRight.green, palette.topRight.blue)
        shader.setFloatUniform("uColBl", palette.bottomLeft.red, palette.bottomLeft.green, palette.bottomLeft.blue)
        shader.setFloatUniform("uColBr", palette.bottomRight.red, palette.bottomRight.green, palette.bottomRight.blue)
        drawRect(brush = brush)
    }
}

@Composable
private fun YouTube2SoftwareBackdrop(
    geometry: AmbientViewportGeometry,
    palette: YouTube2AmbientPalette,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(geometry, palette) {
        renderYouTube2SoftwareBitmap(geometry, palette).asImageBitmap()
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val dstWidth = size.width.roundToInt().coerceAtLeast(1)
        val dstHeight = size.height.roundToInt().coerceAtLeast(1)
        drawImage(
            image = imageBitmap,
            dstSize = IntSize(dstWidth, dstHeight),
            filterQuality = FilterQuality.Medium,
        )
    }
}

private fun renderYouTube2SoftwareBitmap(
    geometry: AmbientViewportGeometry,
    palette: YouTube2AmbientPalette,
): Bitmap {
    val width = 64
    val height = 36
    val pixels = IntArray(width * height)

    for (py in 0 until height) {
        val uvY = (py + 0.5f) / height
        val videoUvY = (uvY - geometry.centerY) * geometry.scaleY + 0.5f
        val edgeY = videoUvY.coerceIn(0f, 1f)
        val dy = videoUvY - edgeY
        val sy = smoothstep01(edgeY)

        for (px in 0 until width) {
            val uvX = (px + 0.5f) / width
            val videoUvX = (uvX - geometry.centerX) * geometry.scaleX + 0.5f
            if (videoUvX in 0f..1f && videoUvY in 0f..1f) {
                pixels[py * width + px] = android.graphics.Color.BLACK
                continue
            }

            val edgeX = videoUvX.coerceIn(0f, 1f)
            val dx = videoUvX - edgeX
            val dist = sqrt(dx * dx + dy * dy)
            if (dist >= YOUTUBE2_MAX_DIST) {
                pixels[py * width + px] = android.graphics.Color.BLACK
                continue
            }

            val fade = exp(-dist * YOUTUBE2_FADE_CURVE)
            if (fade * YOUTUBE2_INTENSITY < YOUTUBE2_MIN_VISIBILITY) {
                pixels[py * width + px] = android.graphics.Color.BLACK
                continue
            }

            val sx = smoothstep01(edgeX)
            val topR = lerp(palette.topLeft.red, palette.topRight.red, sx)
            val topG = lerp(palette.topLeft.green, palette.topRight.green, sx)
            val topB = lerp(palette.topLeft.blue, palette.topRight.blue, sx)

            val botR = lerp(palette.bottomLeft.red, palette.bottomRight.red, sx)
            val botG = lerp(palette.bottomLeft.green, palette.bottomRight.green, sx)
            val botB = lerp(palette.bottomLeft.blue, palette.bottomRight.blue, sx)

            var r = lerp(topR, botR, sy)
            var g = lerp(topG, botG, sy)
            var b = lerp(topB, botB, sy)

            val luma = r * 0.2126f + g * 0.7152f + b * 0.0722f
            r = lerp(luma, r, YOUTUBE2_SAT_BOOST)
            g = lerp(luma, g, YOUTUBE2_SAT_BOOST)
            b = lerp(luma, b, YOUTUBE2_SAT_BOOST)

            val scale = YOUTUBE2_INTENSITY * fade
            val dither = (ign(px + 0.5f, py + 0.5f) - 0.5f) * 0.004f
            val ir = ((r * scale + dither).coerceIn(0f, 1f) * 255f).roundToInt()
            val ig = ((g * scale + dither).coerceIn(0f, 1f) * 255f).roundToInt()
            val ib = ((b * scale + dither).coerceIn(0f, 1f) * 255f).roundToInt()
            pixels[py * width + px] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun calculateAmbientGeometry(
    containerBounds: AndroidRect?,
    videoViewRect: AndroidRect?,
): AmbientViewportGeometry? {
    if (containerBounds == null || videoViewRect == null) return null
    val containerWidth = containerBounds.width().toFloat()
    val containerHeight = containerBounds.height().toFloat()
    val videoWidth = videoViewRect.width().toFloat()
    val videoHeight = videoViewRect.height().toFloat()
    if (containerWidth <= 0f || containerHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) return null

    val left = (videoViewRect.left - containerBounds.left).toFloat()
    val top = (videoViewRect.top - containerBounds.top).toFloat()
    val hasBars = left >= 1f ||
        top >= 1f ||
        left + videoWidth <= containerWidth - 1f ||
        top + videoHeight <= containerHeight - 1f

    return AmbientViewportGeometry(
        scaleX = containerWidth / videoWidth,
        scaleY = containerHeight / videoHeight,
        centerX = (left + videoWidth * 0.5f) / containerWidth,
        centerY = (top + videoHeight * 0.5f) / containerHeight,
        hasBars = hasBars,
    )
}

private val youtube2PixelCopyHandler: Handler by lazy {
    val thread = HandlerThread("YouTube2AmbienceCopy").apply {
        isDaemon = true
        start()
    }
    Handler(thread.looper)
}

private suspend fun captureQuadrantPalette(
    renderView: View?,
    window: Window?,
    sourceRect: AndroidRect,
    shouldUseBt709ColorSpace: Boolean,
): QuadrantSampleResult = when (renderView) {
    is SurfaceView -> captureSurfaceQuadrants(
        surfaceView = renderView,
        shouldUseBt709ColorSpace = shouldUseBt709ColorSpace,
    )
    is TextureView -> captureTextureQuadrants(renderView)
    null ->
        window
            ?.let { captureWindowQuadrants(window = it, sourceRect = sourceRect) }
            ?: QuadrantSampleResult.Failure("window_missing")
    else -> QuadrantSampleResult.Failure("unsupported_render_view")
}

private suspend fun captureSurfaceQuadrants(
    surfaceView: SurfaceView,
    shouldUseBt709ColorSpace: Boolean,
): QuadrantSampleResult = suspendCancellableCoroutine { continuation ->
    if (!surfaceView.canCaptureAmbienceFrame()) {
        continuation.resume(QuadrantSampleResult.Failure("render_view_not_ready"))
        return@suspendCancellableCoroutine
    }

    val captureSize = surfaceView.ambienceCaptureSize() ?: run {
        continuation.resume(QuadrantSampleResult.Failure("invalid_render_view_size"))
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
                if (result == PixelCopy.SUCCESS) {
                    bitmap.finalizeSurfacePixelCopyColorSpace(shouldUseBt709ColorSpace)
                    val sampled = bitmap.extractYouTube2Quadrants()
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(sampled)
                } else {
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(QuadrantSampleResult.Failure("pixel_copy_failed"))
                }
            },
            youtube2PixelCopyHandler,
        )
    } catch (_: IllegalArgumentException) {
        bitmap.recycle()
        if (continuation.isActive) continuation.resume(QuadrantSampleResult.Failure("pixel_copy_exception"))
    }
}

private fun captureTextureQuadrants(textureView: TextureView): QuadrantSampleResult {
    if (!textureView.canCaptureAmbienceFrame() || !textureView.isAvailable) {
        return QuadrantSampleResult.Failure("texture_not_ready")
    }
    val captureSize = textureView.ambienceCaptureSize()
        ?: return QuadrantSampleResult.Failure("invalid_render_view_size")
    val bitmap = Bitmap.createBitmap(captureSize.width, captureSize.height, Bitmap.Config.ARGB_8888)
    textureView.getBitmap(bitmap)
    return bitmap.extractYouTube2Quadrants().also { bitmap.recycle() }
}

private suspend fun captureWindowQuadrants(
    window: Window,
    sourceRect: AndroidRect,
): QuadrantSampleResult = suspendCancellableCoroutine { continuation ->
    val captureSize = sourceRect.ambienceCaptureSize() ?: run {
        continuation.resume(QuadrantSampleResult.Failure("invalid_source_rect"))
        return@suspendCancellableCoroutine
    }
    val bitmap = Bitmap.createBitmap(captureSize.width, captureSize.height, Bitmap.Config.ARGB_8888)
    try {
        PixelCopy.request(
            window,
            sourceRect,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    val sampled = bitmap.extractYouTube2Quadrants()
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(sampled)
                } else {
                    bitmap.recycle()
                    if (continuation.isActive) continuation.resume(QuadrantSampleResult.Failure("pixel_copy_failed"))
                }
            },
            youtube2PixelCopyHandler,
        )
    } catch (_: IllegalArgumentException) {
        bitmap.recycle()
        if (continuation.isActive) continuation.resume(QuadrantSampleResult.Failure("pixel_copy_exception"))
    }
}

private fun Bitmap.extractYouTube2Quadrants(): QuadrantSampleResult {
    val luma = ambienceFrameLuma()
    // 对齐 mpvRx4 AmbientModeManager 的 18%-28% 内缩四象限双点采样，避开黑边和角标
    val colTl = averageSamplePair(0.18f, 0.20f, 0.28f, 0.28f)
    val colTr = averageSamplePair(0.82f, 0.20f, 0.72f, 0.28f)
    val colBl = averageSamplePair(0.18f, 0.80f, 0.28f, 0.72f)
    val colBr = averageSamplePair(0.82f, 0.80f, 0.72f, 0.72f)
    return QuadrantSampleResult.Success(
        palette = YouTube2AmbientPalette(
            topLeft = colTl,
            topRight = colTr,
            bottomLeft = colBl,
            bottomRight = colBr,
        ),
        luma = luma,
    )
}

private fun Bitmap.averageSamplePair(
    u1: Float,
    v1: Float,
    u2: Float,
    v2: Float,
): Color {
    val c1 = sampleNeighborhood(u1, v1)
    val c2 = sampleNeighborhood(u2, v2)
    return Color(
        red = (c1.red + c2.red) * 0.5f,
        green = (c1.green + c2.green) * 0.5f,
        blue = (c1.blue + c2.blue) * 0.5f,
        alpha = 1f,
    )
}

private fun Bitmap.sampleNeighborhood(
    u: Float,
    v: Float,
): Color {
    val cx = (u * (width - 1)).roundToInt().coerceIn(0, width - 1)
    val cy = (v * (height - 1)).roundToInt().coerceIn(0, height - 1)
    var rSum = 0f
    var gSum = 0f
    var bSum = 0f
    var count = 0
    for (dy in -1..1) {
        val y = (cy + dy).coerceIn(0, height - 1)
        for (dx in -1..1) {
            val x = (cx + dx).coerceIn(0, width - 1)
            val pixel = getPixel(x, y)
            rSum += (pixel shr 16 and 0xff) / 255f
            gSum += (pixel shr 8 and 0xff) / 255f
            bSum += (pixel and 0xff) / 255f
            count++
        }
    }
    return Color(
        red = rSum / count,
        green = gSum / count,
        blue = bSum / count,
        alpha = 1f,
    )
}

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
        return AmbienceFrameLuma(average = 0f, max = 0f, visiblePixelCount = 0)
    }
    return AmbienceFrameLuma(
        average = totalLuma / visiblePixelCount,
        max = maxLuma,
        visiblePixelCount = visiblePixelCount,
    )
}

internal fun Player.canUseAmbienceMode(): Boolean {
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

private sealed interface QuadrantSampleResult {
    data class Success(
        val palette: YouTube2AmbientPalette,
        val luma: AmbienceFrameLuma,
    ) : QuadrantSampleResult

    data class Failure(val reason: String) : QuadrantSampleResult
}

private data class AmbienceCaptureSize(
    val width: Int,
    val height: Int,
)

private data class AmbienceFrameLuma(
    val average: Float,
    val max: Float,
    val visiblePixelCount: Int,
) {
    fun isNearBlackAmbienceFrame(): Boolean = visiblePixelCount == 0 ||
        (average <= AMBIENCE_NEAR_BLACK_AVG_LUMA && max <= AMBIENCE_NEAR_BLACK_MAX_LUMA)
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

private fun View.ambienceCaptureSize(): AmbienceCaptureSize? = ambienceCaptureSize(width, height)

private fun AndroidRect.ambienceCaptureSize(): AmbienceCaptureSize? = ambienceCaptureSize(width(), height())

private fun ambienceCaptureSize(
    sourceWidth: Int,
    sourceHeight: Int,
): AmbienceCaptureSize? {
    if (sourceWidth <= 0 || sourceHeight <= 0) return null
    val scale = (AMBIENCE_SAMPLE_MAX_SIZE.toFloat() / maxOf(sourceWidth, sourceHeight)).coerceAtMost(1f)
    return AmbienceCaptureSize(
        width = (sourceWidth * scale).roundToInt().coerceAtLeast(1),
        height = (sourceHeight * scale).roundToInt().coerceAtLeast(1),
    )
}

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

private fun smoothstep01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerp(
    start: Float,
    end: Float,
    fraction: Float,
): Float = start + (end - start) * fraction

private fun ign(
    x: Float,
    y: Float,
): Float {
    val d = x * 0.06711056f + y * 0.00583715f
    val f = d - floor(d)
    val v = 52.9829189f * f
    return v - floor(v)
}

private const val YOUTUBE2_AGSL_SHADER = """
    uniform float2 uResolution;
    uniform float2 uScale;
    uniform float2 uCenter;
    uniform float3 uColTl;
    uniform float3 uColTr;
    uniform float3 uColBl;
    uniform float3 uColBr;

    float ign(float2 p) {
        float3 magic = float3(0.06711056, 0.00583715, 52.9829189);
        return fract(magic.z * fract(dot(p, magic.xy)));
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uResolution, float2(1.0));
        float2 video_uv = (uv - uCenter) * uScale + 0.5;

        if (video_uv.x >= 0.0 && video_uv.x <= 1.0 &&
            video_uv.y >= 0.0 && video_uv.y <= 1.0) {
            return half4(0.0, 0.0, 0.0, 1.0);
        }

        float2 edge_uv = clamp(video_uv, 0.0, 1.0);
        float dist = length(video_uv - edge_uv);
        if (dist >= 2.4) {
            return half4(0.0, 0.0, 0.0, 1.0);
        }

        float fade = exp(-dist * 2.5);
        if (fade * 0.30 < 0.0015) {
            return half4(0.0, 0.0, 0.0, 1.0);
        }

        float2 s = smoothstep(0.0, 1.0, edge_uv);
        float3 col_top = mix(uColTl, uColTr, s.x);
        float3 col_bot = mix(uColBl, uColBr, s.x);
        float3 avg_color = mix(col_top, col_bot, s.y);

        float luma = dot(avg_color, float3(0.2126, 0.7152, 0.0722));
        avg_color = mix(float3(luma), avg_color, 1.3);
        avg_color *= 0.30 * fade;

        float dither = (ign(fragCoord) - 0.5) * 0.004;
        avg_color = clamp(avg_color + dither, 0.0, 1.0);
        return half4(avg_color, 1.0);
    }
"""
