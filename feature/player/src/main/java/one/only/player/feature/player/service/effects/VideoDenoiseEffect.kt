package one.only.player.feature.player.service.effects

import android.content.Context
import android.opengl.GLES20
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * 源自 mpvRx 的 5x5 双边保边降噪着色器效果。
 */
@OptIn(UnstableApi::class)
internal class VideoDenoiseEffect(
    transition: VideoFilterTransition,
    transitionDurationMs: Long,
) : GlEffect {

    private val state = DenoiseEffectState(
        initialTransition = transition,
        transitionDurationMs = transitionDurationMs,
    )

    fun updateTransition(transition: VideoFilterTransition) {
        state.updateTransition(transition)
    }

    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean,
    ): GlShaderProgram = VideoDenoiseShaderProgram(
        useHdr = useHdr,
        state = state,
    )

    override fun isNoOp(
        inputWidth: Int,
        inputHeight: Int,
    ): Boolean = false

    private class VideoDenoiseShaderProgram(
        useHdr: Boolean,
        private val state: DenoiseEffectState,
    ) : BaseGlShaderProgram(useHdr, 1) {

        private val glProgram = createGlProgram()

        init {
            val identityMatrix = GlUtil.create4x4IdentityMatrix()
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                POSITION_COMPONENT_COUNT,
            )
            glProgram.setFloatsUniform("uTransformationMatrix", identityMatrix)
            glProgram.setFloatsUniform("uTexTransformationMatrix", identityMatrix)
        }

        override fun configure(
            inputWidth: Int,
            inputHeight: Int,
        ): Size {
            glProgram.setFloatsUniform(
                "uTexelSize",
                floatArrayOf(
                    1f / inputWidth,
                    1f / inputHeight,
                ),
            )
            return Size(inputWidth, inputHeight)
        }

        override fun drawFrame(
            inputTexId: Int,
            presentationTimeUs: Long,
        ) {
            try {
                glProgram.use()
                setDenoiseUniforms()
                glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
                glProgram.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
                GlUtil.checkGlError()
            } catch (exception: GlUtil.GlException) {
                throw VideoFrameProcessingException(exception, presentationTimeUs)
            }
        }

        override fun release() {
            super.release()
            try {
                glProgram.delete()
            } catch (exception: GlUtil.GlException) {
                throw VideoFrameProcessingException(exception)
            }
        }

        private fun setDenoiseUniforms() {
            val denoise = state.currentDenoise(SystemClock.elapsedRealtime()).coerceIn(0f, 1f)
            val strength = BASE_STRENGTH + STRENGTH_SPAN * denoise
            val radius = BASE_RADIUS + RADIUS_SPAN * denoise
            glProgram.setFloatUniform("uDenoiseAmount", denoise)
            glProgram.setFloatUniform("uStrength", strength)
            glProgram.setFloatUniform("uRadius", radius)
            glProgram.setFloatUniform("uCurve", DEFAULT_CURVE)
        }

        private fun createGlProgram(): GlProgram = try {
            GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (exception: GlUtil.GlException) {
            throw VideoFrameProcessingException(exception)
        }
    }

    private class DenoiseEffectState(
        initialTransition: VideoFilterTransition,
        private val transitionDurationMs: Long,
    ) {
        @Volatile
        private var transition: VideoFilterTransition = initialTransition

        fun updateTransition(transition: VideoFilterTransition) {
            this.transition = transition
        }

        fun currentDenoise(currentMs: Long): Float = transition.currentFilters(
            currentMs = currentMs,
            durationMs = transitionDurationMs,
        ).denoise
    }

    private companion object {
        private const val POSITION_COMPONENT_COUNT = 4
        private const val VERTEX_COUNT = 4
        private const val BASE_STRENGTH = 0.01f
        private const val STRENGTH_SPAN = 0.24f
        private const val BASE_RADIUS = 0.75f
        private const val RADIUS_SPAN = 0.75f
        private const val DEFAULT_CURVE = 1.0f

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

        private const val FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uDenoiseAmount;
            uniform float uStrength;
            uniform float uRadius;
            uniform float uCurve;
            varying vec2 vTexSamplingCoord;

            vec3 intensityWeight(vec3 value, vec3 sigma, vec3 centre) {
              vec3 scaled = (value - centre) / sigma;
              return exp(-0.5 * scaled * scaled);
            }

            float spatialWeight(float distance, float sigma) {
              float scaled = distance / sigma;
              return exp(-0.5 * scaled * scaled);
            }

            void main() {
              vec4 centerSample = texture2D(uTexSampler, vTexSamplingCoord);
              if (uDenoiseAmount <= 0.0) {
                gl_FragColor = centerSample;
                return;
              }

              vec2 halfTexel = uTexelSize * 0.5;
              vec3 centre = centerSample.rgb;
              vec3 iSigma = max(pow(max(centre, vec3(0.0)) + vec3(0.0001), vec3(uCurve)) * uStrength, vec3(0.0001));
              float sSigma = max(uRadius, 0.05);
              vec3 sum = vec3(0.0);
              vec3 total = vec3(0.0);

              for (int y = -2; y <= 2; ++y) {
                for (int x = -2; x <= 2; ++x) {
                  vec2 offset = vec2(float(x), float(y));
                  vec2 tapUv = clamp(vTexSamplingCoord + offset * uTexelSize, halfTexel, vec2(1.0) - halfTexel);
                  vec3 tap = texture2D(uTexSampler, tapUv).rgb;
                  vec3 w = intensityWeight(tap, iSigma, centre) * spatialWeight(length(offset), sSigma);
                  sum += w * tap;
                  total += w;
                }
              }

              gl_FragColor = vec4(sum / max(total, vec3(1e-5)), centerSample.a);
            }
        """
    }
}
