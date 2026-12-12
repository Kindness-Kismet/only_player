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

@OptIn(UnstableApi::class)
internal class VideoFiltersEffect(
    transition: VideoFilterTransition,
    transitionDurationMs: Long,
) : GlEffect {

    private val state = VideoFiltersEffectState(
        initialTransition = transition,
        transitionDurationMs = transitionDurationMs,
    )

    fun updateTransition(transition: VideoFilterTransition) {
        state.updateTransition(transition)
    }

    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean,
    ): GlShaderProgram = VideoFiltersShaderProgram(
        useHdr = useHdr,
        state = state,
    )

    override fun isNoOp(
        inputWidth: Int,
        inputHeight: Int,
    ): Boolean = false

    private class VideoFiltersShaderProgram(
        useHdr: Boolean,
        private val state: VideoFiltersEffectState,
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
                setFilterUniforms()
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

        private fun setFilterUniforms() {
            val filters = state.currentFilters(SystemClock.elapsedRealtime())
            glProgram.setFloatUniform("uBrightness", filters.brightness)
            glProgram.setFloatUniform("uContrast", filters.contrast)
            glProgram.setFloatUniform("uSaturation", filters.saturation)
            glProgram.setFloatUniform("uHue", filters.hue)
            glProgram.setFloatUniform("uGamma", filters.gamma)
            val sharpness = kotlin.math.sqrt(filters.sharpening.coerceAtLeast(0f)) * SHARPNESS_SCALE
            glProgram.setFloatUniform("uSharpness", sharpness)
            val lineArt = filters.lineArt.coerceIn(0f, 1f) * LINE_ART_MAX_PARAM
            glProgram.setFloatUniform("uLineArt", lineArt)
        }

        private fun createGlProgram(): GlProgram = try {
            GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (exception: GlUtil.GlException) {
            throw VideoFrameProcessingException(exception)
        }
    }

    private class VideoFiltersEffectState(
        initialTransition: VideoFilterTransition,
        private val transitionDurationMs: Long,
    ) {
        @Volatile
        private var transition: VideoFilterTransition = initialTransition

        fun updateTransition(transition: VideoFilterTransition) {
            this.transition = transition
        }

        fun currentFilters(currentMs: Long): VideoFilterPreferences = transition.currentFilters(
            currentMs = currentMs,
            durationMs = transitionDurationMs,
        )
    }

    private companion object {
        private const val POSITION_COMPONENT_COUNT = 4
        private const val VERTEX_COUNT = 4
        private const val SHARPNESS_SCALE = 1.0f
        private const val LINE_ART_MAX_PARAM = 5.0f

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
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uHue;
            uniform float uGamma;
            uniform float uSharpness;
            uniform float uLineArt;
            varying vec2 vTexSamplingCoord;

            vec3 rotateHue(vec3 color, float hue) {
              float angle = hue * 0.01745329252;
              float sine = sin(angle);
              float cosine = cos(angle);
              vec3 yiq = vec3(
                dot(color, vec3(0.299, 0.587, 0.114)),
                dot(color, vec3(0.596, -0.274, -0.322)),
                dot(color, vec3(0.211, -0.523, 0.312))
              );
              vec2 chroma = vec2(
                yiq.y * cosine - yiq.z * sine,
                yiq.y * sine + yiq.z * cosine
              );
              yiq = vec3(yiq.x, chroma.x, chroma.y);
              return vec3(
                dot(yiq, vec3(1.0, 0.956, 0.621)),
                dot(yiq, vec3(1.0, -0.272, -0.647)),
                dot(yiq, vec3(1.0, -1.106, 1.703))
              );
            }

            vec3 applyColorFilters(vec3 color) {
              float luma;

              if (uBrightness != 0.0) {
                color = clamp(color + vec3(uBrightness), 0.0, 1.0);
              }
              if (uContrast != 0.0) {
                color = clamp((color - vec3(0.5)) * (1.0 + uContrast) + vec3(0.5), 0.0, 1.0);
              }
              if (uHue != 0.0) {
                color = clamp(rotateHue(color, uHue), 0.0, 1.0);
              }
              if (uSaturation != 0.0) {
                luma = dot(color, vec3(0.299, 0.587, 0.114));
                color = clamp(mix(vec3(luma), color, 1.0 + uSaturation / 100.0), 0.0, 1.0);
              }
              if (uGamma != 1.0) {
                color = clamp(pow(color, vec3(1.0 / max(uGamma, 0.1))), 0.0, 1.0);
              }
              return color;
            }

            // 9-tap 扩展 FSR RCAS + Luma USM + Valley Darken（源自 mpv line art 锐化补丁）
            vec3 applyLineArtSharpen(vec3 baseRgb, float param) {
              vec3 tc = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, -uTexelSize.y)).rgb;
              vec3 ml = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, 0.0)).rgb;
              vec3 mr = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, 0.0)).rgb;
              vec3 bc = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, uTexelSize.y)).rgb;
              vec3 tl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
              vec3 tr = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, -uTexelSize.y)).rgb;
              vec3 bl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, uTexelSize.y)).rgb;
              vec3 br = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, uTexelSize.y)).rgb;

              const vec3 lumaCoeff = vec3(0.299, 0.587, 0.114);
              float e  = dot(baseRgb, lumaCoeff);
              float b  = dot(tc, lumaCoeff);
              float d  = dot(ml, lumaCoeff);
              float f  = dot(mr, lumaCoeff);
              float h  = dot(bc, lumaCoeff);
              float g1 = dot(tl, lumaCoeff);
              float g2 = dot(tr, lumaCoeff);
              float g3 = dot(bl, lumaCoeff);
              float g4 = dot(br, lumaCoeff);

              float mnC = min(min(b, d), min(f, h));
              float mxC = max(max(b, d), max(f, h));
              float mnD = min(min(g1, g2), min(g3, g4));
              float mxD = max(max(g1, g2), max(g3, g4));
              float mn1 = min(mnC, mnD);
              float mx1 = max(mxC, mxD);

              // 分母减 1e-5 防止 mn1 接近 1.0 时符号反转导致纯白高光失真
              float hitMinL = min(mn1, e) / (6.0 * mx1 + 1e-5);
              float hitMaxL = (1.0 - max(mx1, e)) / (6.0 * mn1 - 6.0 - 1e-5);
              float lobeL = max(-hitMinL, hitMaxL);
              float lobe = max(-0.125, min(lobeL, 0.0)) * clamp(param * 0.2, 0.0, 1.0);

              float avg8 = (b + d + f + h + g1 + g2 + g3 + g4) * 0.125;
              float nz = avg8 - e;
              float nzRange = mx1 - mn1;
              nz = clamp(abs(nz) / (nzRange + 1e-5), 0.0, 1.0);
              nz = -0.5 * nz + 1.0;
              lobe *= nz;

              float rcpL = 1.0 / (6.0 * lobe + 1.0);
              vec3 cardSum = tc + ml + mr + bc;
              vec3 diagSum = tl + tr + bl + br;
              vec3 outRgb = clamp((lobe * (cardSum + 0.5 * diagSum) + baseRgb) * rcpL, 0.0, 1.0);

              float blur9 = (b + d + f + h + g1 + g2 + g3 + g4 + e) * (1.0 / 9.0);
              float usmDetail = e - blur9;
              float usmStr = param * 0.3;
              float rcasLuma = dot(outRgb, lumaCoeff);
              float sharpLuma = clamp(rcasLuma + usmDetail * usmStr, 0.0, 1.0);
              outRgb = (rcasLuma > 1e-3) ? clamp(outRgb * (sharpLuma / rcasLuma), 0.0, 1.0) : outRgb;

              float midLuma = (mn1 + mx1) * 0.5;
              float valley = clamp((midLuma - e) * 8.0 / max(mx1, 0.1), 0.0, 1.0);
              float lumaGate = 1.0 - smoothstep(0.08, 0.88, e);
              float delta = min(param * 0.12 * valley * e * lumaGate, e * 0.35);
              outRgb *= clamp((e - delta) / max(e, 1e-5), 0.0, 1.0);
              return outRgb;
            }

            void main() {
              vec4 center = texture2D(uTexSampler, vTexSamplingCoord);
              vec3 sourceColor = center.rgb;

              if (uLineArt > 0.0) {
                sourceColor = applyLineArtSharpen(sourceColor, uLineArt);
              }

              if (uSharpness > 0.0) {
                vec3 north = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, -uTexelSize.y)).rgb;
                vec3 south = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, uTexelSize.y)).rgb;
                vec3 west = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, 0.0)).rgb;
                vec3 east = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 northwest = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 northeast = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 southwest = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, uTexelSize.y)).rgb;
                vec3 southeast = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, uTexelSize.y)).rgb;
                vec3 blur = sourceColor * 0.25 + (north + south + west + east) * 0.125 + (northwest + northeast + southwest + southeast) * 0.0625;
                sourceColor = clamp(sourceColor + (sourceColor - blur) * uSharpness, 0.0, 1.0);
              }

              gl_FragColor = vec4(applyColorFilters(sourceColor), center.a);
            }
        """
    }
}
