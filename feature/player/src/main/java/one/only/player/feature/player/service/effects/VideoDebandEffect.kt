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
 * 基于 mpv 随机采样去色带算法的 Media3 着色器效果。
 */
@OptIn(UnstableApi::class)
internal class VideoDebandEffect(
    transition: VideoFilterTransition,
    transitionDurationMs: Long,
) : GlEffect {

    private val state = DebandEffectState(
        initialTransition = transition,
        transitionDurationMs = transitionDurationMs,
    )

    fun updateTransition(transition: VideoFilterTransition) {
        state.updateTransition(transition)
    }

    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean,
    ): GlShaderProgram = VideoDebandShaderProgram(
        useHdr = useHdr,
        state = state,
    )

    override fun isNoOp(
        inputWidth: Int,
        inputHeight: Int,
    ): Boolean = false

    private class VideoDebandShaderProgram(
        private val useHdr: Boolean,
        private val state: DebandEffectState,
    ) : BaseGlShaderProgram(useHdr, 1) {

        private val glProgram = createGlProgram()
        private var randomSeed = INITIAL_RANDOM_SEED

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
                setDebandUniforms()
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

        private fun setDebandUniforms() {
            val deband = state.currentDeband(SystemClock.elapsedRealtime()).coerceIn(0f, 1f)
            // 0.5 档位对齐 mpv 默认参数：threshold=48、range=16、grain=32
            val threshold = (MAX_MPV_THRESHOLD * deband) / THRESHOLD_DIVISOR
            val range = BASE_MPV_RANGE * (RANGE_OFFSET + deband)
            val hdrGrainScale = if (useHdr) HDR_GRAIN_SCALE else 1f
            val grain = ((MAX_MPV_GRAIN * deband) / GRAIN_DIVISOR) * hdrGrainScale
            randomSeed = (randomSeed * RANDOM_LCG_MUL + RANDOM_LCG_ADD) and RANDOM_LCG_MASK
            val randomFloat = randomSeed.toFloat() / RANDOM_LCG_NORM

            glProgram.setFloatUniform("uDebandStrength", deband)
            glProgram.setFloatUniform("uThreshold", threshold)
            glProgram.setFloatUniform("uRange", range)
            glProgram.setFloatUniform("uGrain", grain)
            glProgram.setFloatUniform("uRandom", randomFloat)
        }

        private fun createGlProgram(): GlProgram = try {
            GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (exception: GlUtil.GlException) {
            throw VideoFrameProcessingException(exception)
        }
    }

    private class DebandEffectState(
        initialTransition: VideoFilterTransition,
        private val transitionDurationMs: Long,
    ) {
        @Volatile
        private var transition: VideoFilterTransition = initialTransition

        fun updateTransition(transition: VideoFilterTransition) {
            this.transition = transition
        }

        fun currentDeband(currentMs: Long): Float = transition.currentFilters(
            currentMs = currentMs,
            durationMs = transitionDurationMs,
        ).deband
    }

    private companion object {
        private const val POSITION_COMPONENT_COUNT = 4
        private const val VERTEX_COUNT = 4
        private const val MAX_MPV_THRESHOLD = 96f
        private const val THRESHOLD_DIVISOR = 16384f
        private const val BASE_MPV_RANGE = 16f
        private const val RANGE_OFFSET = 0.5f
        private const val MAX_MPV_GRAIN = 64f
        private const val GRAIN_DIVISOR = 8192f
        private const val HDR_GRAIN_SCALE = 0.25f
        private const val INITIAL_RANDOM_SEED = 0x13579BDF
        private const val RANDOM_LCG_MUL = 1664525
        private const val RANDOM_LCG_ADD = 1013904223
        private const val RANDOM_LCG_MASK = 0x7FFFFFFF
        private const val RANDOM_LCG_NORM = 2147483648f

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
            uniform float uDebandStrength;
            uniform float uThreshold;
            uniform float uRange;
            uniform float uGrain;
            uniform float uRandom;
            varying vec2 vTexSamplingCoord;

            // 沿用 mpv 低精度 GPU 友好型 PRNG，避免 mod289 溢出
            float mod289(float x) {
              return x - floor(x * (1.0 / 289.0)) * 289.0;
            }

            float permute(float x) {
              return mod289(mod289(34.0 * x + 1.0) * (fract(x) + 1.0));
            }

            float rand(float x) {
              return fract(x * (1.0 / 41.0));
            }

            vec4 sampleSafe(vec2 offsetTexels) {
              vec2 halfTexel = uTexelSize * 0.5;
              vec2 uv = clamp(vTexSamplingCoord + offsetTexels * uTexelSize, halfTexel, vec2(1.0) - halfTexel);
              return texture2D(uTexSampler, uv);
            }

            vec4 debandAverage(float range, inout float h) {
              float dist = rand(h) * range;
              h = permute(h);
              float dir = rand(h) * 6.2831853;
              h = permute(h);
              vec2 o = dist * vec2(cos(dir), sin(dir));

              vec4 ref0 = sampleSafe(vec2(o.x, o.y));
              vec4 ref1 = sampleSafe(vec2(-o.y, o.x));
              vec4 ref2 = sampleSafe(vec2(-o.x, -o.y));
              vec4 ref3 = sampleSafe(vec2(o.y, -o.x));
              return (ref0 + ref1 + ref2 + ref3) * 0.25;
            }

            void main() {
              vec4 color = texture2D(uTexSampler, vTexSamplingCoord);
              if (uDebandStrength <= 0.0) {
                gl_FragColor = color;
                return;
              }

              vec3 m = vec3(vTexSamplingCoord, uRandom) + vec3(1.0);
              float h = permute(permute(permute(m.x) + m.y) + m.z);

              vec4 avg = debandAverage(uRange, h);
              vec4 diff = abs(color - avg);
              color = mix(avg, color, step(vec4(uThreshold), diff));

              vec3 noise;
              noise.x = rand(h);
              h = permute(h);
              noise.y = rand(h);
              h = permute(h);
              noise.z = rand(h);
              color.rgb += uGrain * (noise - vec3(0.5));

              gl_FragColor = color;
            }
        """
    }
}
