package one.only.player.feature.player.service.effects

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLES30
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import kotlin.math.min
import kotlin.math.roundToInt
import one.only.player.core.common.Logger

/**
 * 基于 mpv 6 抽头可分离 Spline36 核与抗振铃钳位的缩放效果。
 */
@OptIn(UnstableApi::class)
internal class Spline36ScalerEffect(
    private val viewportWidth: Int,
    private val viewportHeight: Int,
) : GlEffect {

    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean,
    ): GlShaderProgram {
        val displayMetrics = context.resources.displayMetrics
        val targetWidth = viewportWidth.takeIf { it > 0 } ?: displayMetrics.widthPixels
        val targetHeight = viewportHeight.takeIf { it > 0 } ?: displayMetrics.heightPixels
        return Spline36ShaderProgram(
            useHdr = useHdr,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
        )
    }

    override fun isNoOp(
        inputWidth: Int,
        inputHeight: Int,
    ): Boolean = false

    private class Spline36ShaderProgram(
        private val useHdr: Boolean,
        private val targetWidth: Int,
        private val targetHeight: Int,
    ) : BaseGlShaderProgram(useHdr, 1) {

        private val splineProgram = createGlProgram(SPLINE36_FRAGMENT_SHADER)
        private val passthroughProgram = createGlProgram(PASSTHROUGH_FRAGMENT_SHADER)

        private var inputWidth = 0
        private var inputHeight = 0
        private var outputWidth = 0
        private var outputHeight = 0
        private var shouldScale = false

        private var intermediateTexId = 0
        private var intermediateFboId = 0
        private val savedFboBuffer = IntArray(1)
        private val savedViewportBuffer = IntArray(4)

        init {
            val identityMatrix = GlUtil.create4x4IdentityMatrix()
            configureProgramGeometry(splineProgram, identityMatrix)
            configureProgramGeometry(passthroughProgram, identityMatrix)
        }

        override fun configure(
            inputWidth: Int,
            inputHeight: Int,
        ): Size {
            this.inputWidth = inputWidth
            this.inputHeight = inputHeight
            val resolvedOutput = resolveOutputSize(
                inputWidth = inputWidth,
                inputHeight = inputHeight,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
            )
            outputWidth = resolvedOutput.width
            outputHeight = resolvedOutput.height
            shouldScale = outputWidth > inputWidth || outputHeight > inputHeight

            releaseIntermediateTarget()
            if (shouldScale && !createIntermediateTarget(outputWidth, inputHeight)) {
                shouldScale = false
                outputWidth = inputWidth
                outputHeight = inputHeight
            }
            return Size(outputWidth, outputHeight)
        }

        override fun drawFrame(
            inputTexId: Int,
            presentationTimeUs: Long,
        ) {
            try {
                if (!shouldScale || intermediateTexId == 0 || intermediateFboId == 0) {
                    drawPassthrough(inputTexId)
                    return
                }

                GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, savedFboBuffer, 0)
                GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, savedViewportBuffer, 0)

                // 第一遍：水平方向 Spline36 缩放至 outputWidth x inputHeight
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, intermediateFboId)
                GLES20.glViewport(0, 0, outputWidth, inputHeight)
                drawSplinePass(
                    sourceTexId = inputTexId,
                    sourceWidth = inputWidth,
                    sourceHeight = inputHeight,
                    dirX = 1f,
                    dirY = 0f,
                )

                // 第二遍：垂直方向 Spline36 缩放至 outputWidth x outputHeight
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, savedFboBuffer[0])
                GLES20.glViewport(
                    savedViewportBuffer[0],
                    savedViewportBuffer[1],
                    savedViewportBuffer[2],
                    savedViewportBuffer[3],
                )
                drawSplinePass(
                    sourceTexId = intermediateTexId,
                    sourceWidth = outputWidth,
                    sourceHeight = inputHeight,
                    dirX = 0f,
                    dirY = 1f,
                )
            } catch (exception: GlUtil.GlException) {
                throw VideoFrameProcessingException(exception, presentationTimeUs)
            }
        }

        override fun release() {
            super.release()
            releaseIntermediateTarget()
            try {
                splineProgram.delete()
                passthroughProgram.delete()
            } catch (exception: GlUtil.GlException) {
                throw VideoFrameProcessingException(exception)
            }
        }

        private fun drawPassthrough(inputTexId: Int) {
            passthroughProgram.use()
            passthroughProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            passthroughProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
            GlUtil.checkGlError()
        }

        private fun drawSplinePass(
            sourceTexId: Int,
            sourceWidth: Int,
            sourceHeight: Int,
            dirX: Float,
            dirY: Float,
        ) {
            splineProgram.use()
            splineProgram.setFloatsUniform(
                "uSourceSize",
                floatArrayOf(sourceWidth.toFloat(), sourceHeight.toFloat()),
            )
            splineProgram.setFloatsUniform(
                "uTexelSize",
                floatArrayOf(1f / sourceWidth, 1f / sourceHeight),
            )
            splineProgram.setFloatsUniform("uDirection", floatArrayOf(dirX, dirY))
            splineProgram.setFloatUniform("uAntiring", ANTIRING_STRENGTH)
            splineProgram.setSamplerTexIdUniform("uTexSampler", sourceTexId, 0)
            splineProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
            GlUtil.checkGlError()
        }

        private fun createIntermediateTarget(
            width: Int,
            height: Int,
        ): Boolean {
            val textures = IntArray(1)
            val fbos = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            val texId = textures[0]
            if (texId == 0) return false

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            if (useHdr) {
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D,
                    0,
                    GLES30.GL_RGBA16F,
                    width,
                    height,
                    0,
                    GLES20.GL_RGBA,
                    GLES30.GL_HALF_FLOAT,
                    null,
                )
            } else {
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D,
                    0,
                    GLES20.GL_RGBA,
                    width,
                    height,
                    0,
                    GLES20.GL_RGBA,
                    GLES20.GL_UNSIGNED_BYTE,
                    null,
                )
            }

            GLES20.glGenFramebuffers(1, fbos, 0)
            val fboId = fbos[0]
            if (fboId == 0) {
                GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
                return false
            }

            GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, savedFboBuffer, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                texId,
                0,
            )
            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, savedFboBuffer[0])
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

            if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                Logger.error(TAG, "Spline36 intermediate FBO incomplete: status=$status size=${width}x$height")
                GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
                GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
                return false
            }

            intermediateTexId = texId
            intermediateFboId = fboId
            return true
        }

        private fun releaseIntermediateTarget() {
            if (intermediateFboId != 0) {
                GLES20.glDeleteFramebuffers(1, intArrayOf(intermediateFboId), 0)
                intermediateFboId = 0
            }
            if (intermediateTexId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(intermediateTexId), 0)
                intermediateTexId = 0
            }
        }

        private fun configureProgramGeometry(
            program: GlProgram,
            identityMatrix: FloatArray,
        ) {
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                POSITION_COMPONENT_COUNT,
            )
            program.setFloatsUniform("uTransformationMatrix", identityMatrix)
            program.setFloatsUniform("uTexTransformationMatrix", identityMatrix)
        }

        private fun createGlProgram(fragmentShader: String): GlProgram = try {
            GlProgram(VERTEX_SHADER, fragmentShader)
        } catch (exception: GlUtil.GlException) {
            throw VideoFrameProcessingException(exception)
        }
    }

    internal companion object {
        private const val TAG = "Spline36ScalerEffect"
        private const val POSITION_COMPONENT_COUNT = 4
        private const val VERTEX_COUNT = 4
        private const val ANTIRING_STRENGTH = 0.8f
        private const val MAX_UPSCALE_FACTOR = 2.5f
        private const val MAX_OUTPUT_DIMENSION = 3840

        internal fun resolveOutputSize(
            inputWidth: Int,
            inputHeight: Int,
            targetWidth: Int,
            targetHeight: Int,
        ): Size {
            if (inputWidth <= 0 || inputHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) {
                return Size(inputWidth.coerceAtLeast(1), inputHeight.coerceAtLeast(1))
            }

            val fitScale = min(
                targetWidth.toFloat() / inputWidth,
                targetHeight.toFloat() / inputHeight,
            )
            if (fitScale <= 1.02f) {
                return Size(inputWidth, inputHeight)
            }

            val maxScaleByDimension = min(
                MAX_OUTPUT_DIMENSION.toFloat() / inputWidth,
                MAX_OUTPUT_DIMENSION.toFloat() / inputHeight,
            )
            val clampedScale = min(fitScale, min(MAX_UPSCALE_FACTOR, maxScaleByDimension))
            if (clampedScale <= 1.02f) {
                return Size(inputWidth, inputHeight)
            }

            val outWidth = (inputWidth * clampedScale).roundToInt().coerceAtLeast(inputWidth)
            val outHeight = (inputHeight * clampedScale).roundToInt().coerceAtLeast(inputHeight)
            return Size(outWidth, outHeight)
        }

        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            uniform mat4 uTransformationMatrix;
            uniform mat4 uTexTransformationMatrix;
            varying vec2 vTexSamplingCoord;

            void main() {
              gl_Position = uTransformationMatrix * aFramePosition;
              vec4 texturePosition = vec4(aFramePosition.x * 0.5 + 0.5,
                                          aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
              vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
            }
        """

        private const val PASSTHROUGH_FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;

            void main() {
              gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            }
        """

        private const val SPLINE36_FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uSourceSize;
            uniform vec2 uTexelSize;
            uniform vec2 uDirection;
            uniform float uAntiring;
            varying vec2 vTexSamplingCoord;

            // 与 mpv filter_kernels.c 一致的三段式 Spline36 核
            float spline36Weight(float x) {
              if (x < 1.0) {
                return ((13.0 / 11.0 * x - 453.0 / 209.0) * x - 3.0 / 209.0) * x + 1.0;
              }
              if (x < 2.0) {
                float t = x - 1.0;
                return ((-6.0 / 11.0 * t + 270.0 / 209.0) * t - 156.0 / 209.0) * t;
              }
              if (x < 3.0) {
                float t = x - 2.0;
                return ((1.0 / 11.0 * t - 45.0 / 209.0) * t + 26.0 / 209.0) * t;
              }
              return 0.0;
            }

            vec4 sampleClamped(vec2 uv, vec2 halfTexel) {
              return texture2D(uTexSampler, clamp(uv, halfTexel, vec2(1.0) - halfTexel));
            }

            void main() {
              vec2 halfTexel = uTexelSize * 0.5;
              vec2 stepUv = uTexelSize * uDirection;
              float fcoord = dot(fract(vTexSamplingCoord * uSourceSize - vec2(0.5)), uDirection);
              vec2 base = vTexSamplingCoord - fcoord * stepUv - stepUv * 2.0;

              float w0 = spline36Weight(2.0 + fcoord);
              float w1 = spline36Weight(1.0 + fcoord);
              float w2 = spline36Weight(fcoord);
              float w3 = spline36Weight(1.0 - fcoord);
              float w4 = spline36Weight(2.0 - fcoord);
              float w5 = spline36Weight(3.0 - fcoord);
              float wsum = w0 + w1 + w2 + w3 + w4 + w5;

              vec4 c0 = sampleClamped(base, halfTexel);
              vec4 c1 = sampleClamped(base + stepUv, halfTexel);
              vec4 c2 = sampleClamped(base + stepUv * 2.0, halfTexel);
              vec4 c3 = sampleClamped(base + stepUv * 3.0, halfTexel);
              vec4 c4 = sampleClamped(base + stepUv * 4.0, halfTexel);
              vec4 c5 = sampleClamped(base + stepUv * 5.0, halfTexel);

              vec4 result = (c0 * w0 + c1 * w1 + c2 * w2 + c3 * w3 + c4 * w4 + c5 * w5) / max(wsum, 1e-5);
              vec4 lo = min(c2, c3);
              vec4 hi = max(c2, c3);
              gl_FragColor = mix(result, clamp(result, lo, hi), uAntiring);
            }
        """
    }
}
