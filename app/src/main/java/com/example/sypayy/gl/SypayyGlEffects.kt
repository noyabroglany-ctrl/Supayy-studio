package com.example.sypayy.gl

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.sypayy.domain.ChromaKeyConfig
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.KeyframeTrack
import com.example.sypayy.domain.MaskShape
import com.example.sypayy.domain.MaskSpec
import com.example.sypayy.keyframe.KeyframeEvaluator
import kotlin.math.max
import kotlin.math.min

private const val PASSTHROUGH_VERTEX_SHADER = """
attribute vec4 aFramePosition;
varying vec2 vTexSamplingCoord;
void main() {
    gl_Position = aFramePosition;
    vTexSamplingCoord = vec2((aFramePosition.x + 1.0) * 0.5, (aFramePosition.y + 1.0) * 0.5);
}
"""

@OptIn(UnstableApi::class)
class ChromaKeyGlEffect(private val config: ChromaKeyConfig) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(config, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = !config.enabled
}

@OptIn(UnstableApi::class)
private class ChromaKeyShaderProgram(
    private val config: ChromaKeyConfig,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private var glProgram: GlProgram? = null
    private var outputSize = Size(1, 1)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        outputSize = Size(inputWidth, inputHeight)
        if (glProgram == null) {
            try {
                glProgram = GlProgram(PASSTHROUGH_VERTEX_SHADER, FRAGMENT_SHADER)
            } catch (e: Exception) {
                throw VideoFrameProcessingException(e)
            }
        }
        return outputSize
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            val keyInt = config.keyColorHex.toInt()
            val bgInt = config.backgroundColorHex.toInt()
            program.setFloatsUniform(
                "uKeyColor",
                floatArrayOf(Color.red(keyInt) / 255f, Color.green(keyInt) / 255f, Color.blue(keyInt) / 255f)
            )
            val bgAlpha = Color.alpha(bgInt) / 255f
            program.setFloatsUniform(
                "uBgColor",
                floatArrayOf(
                    Color.red(bgInt) / 255f,
                    Color.green(bgInt) / 255f,
                    Color.blue(bgInt) / 255f,
                    if (bgAlpha > 0.01f) bgAlpha else 1f
                )
            )
            program.setFloatUniform("uSimilarity", config.similarity.coerceIn(0.05f, 0.85f))
            program.setFloatUniform("uSmoothness", config.smoothness.coerceIn(0.01f, 0.45f))
            program.setFloatUniform("uSpill", config.spillSuppression.coerceIn(0f, 1f))
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program.bindAttributesAndUniforms()
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec3 uKeyColor;
            uniform vec4 uBgColor;
            uniform float uSimilarity;
            uniform float uSmoothness;
            uniform float uSpill;
            varying vec2 vTexSamplingCoord;

            vec2 rgbToChroma(vec3 rgb) {
                float y = 0.299 * rgb.r + 0.587 * rgb.g + 0.114 * rgb.b;
                float u = (rgb.b - y) * 0.565;
                float v = (rgb.r - y) * 0.713;
                return vec2(u, v);
            }

            void main() {
                vec4 tex = texture2D(uTexSampler, vTexSamplingCoord);
                vec2 cSrc = rgbToChroma(tex.rgb);
                vec2 cKey = rgbToChroma(uKeyColor);
                float dist = distance(cSrc, cKey);
                float mask = smoothstep(uSimilarity, uSimilarity + max(uSmoothness, 0.01), dist);

                // Spill suppression toward luma along key axis
                vec3 fg = tex.rgb;
                if (uSpill > 0.01) {
                    float luma = dot(fg, vec3(0.299, 0.587, 0.114));
                    float spillAmount = (1.0 - smoothstep(uSimilarity, uSimilarity + uSmoothness + 0.22, dist)) * uSpill;
                    fg = mix(fg, vec3(luma), clamp(spillAmount, 0.0, 0.85));
                }
                vec3 composed = mix(uBgColor.rgb, fg, mask);
                gl_FragColor = vec4(composed, tex.a * max(mask, 0.05));
            }
        """
    }
}

@OptIn(UnstableApi::class)
class MaskGlEffect(
    private val mask: MaskSpec,
    private val keyframeTracks: List<KeyframeTrack> = emptyList()
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return MaskShaderProgram(mask, keyframeTracks, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = mask.shape == MaskShape.NONE
}

@OptIn(UnstableApi::class)
private class MaskShaderProgram(
    private val mask: MaskSpec,
    private val keyframeTracks: List<KeyframeTrack>,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private var glProgram: GlProgram? = null
    private var outputSize = Size(1, 1)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        outputSize = Size(inputWidth, inputHeight)
        if (glProgram == null) {
            try {
                glProgram = GlProgram(PASSTHROUGH_VERTEX_SHADER, FRAGMENT_SHADER)
            } catch (e: Exception) {
                throw VideoFrameProcessingException(e)
            }
        }
        return outputSize
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        val localMs = presentationTimeUs / 1000L
        val posX = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.MASK_POS_X, localMs, mask.posX)
        val posY = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.MASK_POS_Y, localMs, mask.posY)
        val w = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.MASK_WIDTH, localMs, mask.width)
        val h = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.MASK_HEIGHT, localMs, mask.height)
        val rot = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.MASK_ROTATION, localMs, mask.rotationDegrees)
        val opacity = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.OPACITY, localMs, 1f)

        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setIntUniform("uShape", mask.shape.ordinal)
            program.setFloatsUniform("uCenter", floatArrayOf(posX, 1f - posY))
            program.setFloatsUniform("uHalfSize", floatArrayOf((w * 0.5f).coerceAtLeast(0.02f), (h * 0.5f).coerceAtLeast(0.02f)))
            program.setFloatUniform("uRotationRad", Math.toRadians(rot.toDouble()).toFloat())
            program.setFloatUniform("uFeather", mask.feather.coerceIn(0.002f, 0.35f))
            program.setIntUniform("uInverted", if (mask.inverted) 1 else 0)
            program.setFloatUniform("uOpacity", opacity.coerceIn(0f, 1f))
            program.setFloatUniform("uAspect", outputSize.width.toFloat() / outputSize.height.coerceAtLeast(1).toFloat())
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program.bindAttributesAndUniforms()
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform int uShape;
            uniform vec2 uCenter;
            uniform vec2 uHalfSize;
            uniform float uRotationRad;
            uniform float uFeather;
            uniform int uInverted;
            uniform float uOpacity;
            uniform float uAspect;
            varying vec2 vTexSamplingCoord;

            float starSdf(vec2 p, float r) {
                float angle = atan(p.y, p.x);
                float len = length(p);
                float spikes = 0.72 + 0.28 * cos(angle * 5.0);
                return len - r * spikes;
            }

            float heartSdf(vec2 p, float r) {
                vec2 q = p / max(r, 0.05);
                q.y -= 0.15;
                float a = atan(q.x, q.y) / 3.14159;
                float len = length(q);
                float hr = 0.68 - 0.32 * abs(a);
                return (len - hr) * r;
            }

            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                vec2 rel = vTexSamplingCoord - uCenter;
                rel.x *= uAspect;
                float c = cos(uRotationRad);
                float s = sin(uRotationRad);
                vec2 p = vec2(rel.x * c + rel.y * s, -rel.x * s + rel.y * c);
                vec2 hs = vec2(uHalfSize.x * uAspect, uHalfSize.y);

                float sdf = -1.0;
                if (uShape == 1) {
                    vec2 d = abs(p) - hs;
                    sdf = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
                } else if (uShape == 2) {
                    vec2 q = p / max(hs, vec2(0.01));
                    sdf = (length(q) - 1.0) * min(hs.x, hs.y);
                } else if (uShape == 3) {
                    sdf = p.y;
                } else if (uShape == 4) {
                    sdf = starSdf(p, min(hs.x, hs.y));
                } else if (uShape == 5) {
                    sdf = heartSdf(p, min(hs.x, hs.y));
                }

                float alpha = 1.0 - smoothstep(-uFeather * 0.5, uFeather * 0.5, sdf);
                if (uInverted == 1) {
                    alpha = 1.0 - alpha;
                }
                alpha *= uOpacity;
                gl_FragColor = vec4(src.rgb * alpha, src.a * alpha);
            }
        """
    }
}

@OptIn(UnstableApi::class)
class ColorGradingCurveAndVignetteGlEffect(
    private val adjustments: ColorAdjustments,
    private val keyframeTracks: List<KeyframeTrack> = emptyList()
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ColorGradingCurveShaderProgram(adjustments, keyframeTracks, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        val hasGrade = adjustments.vignette > 0.01f ||
            adjustments.luminance != 0f ||
            adjustments.midtones != 0f ||
            adjustments.highlights != 0f ||
            adjustments.shadows != 0f ||
            keyframeTracks.any {
                it.property == KeyframeProperty.BRIGHTNESS ||
                    it.property == KeyframeProperty.CONTRAST ||
                    it.property == KeyframeProperty.SATURATION ||
                    it.property == KeyframeProperty.OPACITY
            }
        return !hasGrade
    }
}

@OptIn(UnstableApi::class)
private class ColorGradingCurveShaderProgram(
    private val adj: ColorAdjustments,
    private val keyframeTracks: List<KeyframeTrack>,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private var glProgram: GlProgram? = null
    private var outputSize = Size(1, 1)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        outputSize = Size(inputWidth, inputHeight)
        if (glProgram == null) {
            try {
                glProgram = GlProgram(PASSTHROUGH_VERTEX_SHADER, FRAGMENT_SHADER)
            } catch (e: Exception) {
                throw VideoFrameProcessingException(e)
            }
        }
        return outputSize
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        val localMs = presentationTimeUs / 1000L
        val kfBright = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.BRIGHTNESS, localMs, adj.brightness)
        val kfContrast = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.CONTRAST, localMs, adj.contrast)
        val kfSat = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.SATURATION, localMs, adj.saturation)
        val kfOpacity = KeyframeEvaluator.evaluate(keyframeTracks, KeyframeProperty.OPACITY, localMs, 1f)

        val midPt = adj.rgbCurves.master.getOrNull(1)?.y ?: 0.5f
        val rMid = adj.rgbCurves.red.getOrNull(1)?.y ?: 0.5f
        val gMid = adj.rgbCurves.green.getOrNull(1)?.y ?: 0.5f
        val bMid = adj.rgbCurves.blue.getOrNull(1)?.y ?: 0.5f

        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatUniform("uBrightness", (kfBright - adj.brightness) * 0.45f + adj.luminance * 0.35f)
            program.setFloatUniform("uContrastDelta", (kfContrast - adj.contrast) * 0.65f)
            program.setFloatUniform("uSatDelta", (kfSat - adj.saturation))
            program.setFloatUniform("uHighlights", adj.highlights)
            program.setFloatUniform("uMidtones", adj.midtones + (midPt - 0.5f) * 1.6f)
            program.setFloatUniform("uShadows", adj.shadows)
            program.setFloatsUniform("uRgbMidOffset", floatArrayOf((rMid - 0.5f) * 1.4f, (gMid - 0.5f) * 1.4f, (bMid - 0.5f) * 1.4f))
            program.setFloatUniform("uVignette", adj.vignette.coerceIn(0f, 1f))
            program.setFloatUniform("uOpacity", kfOpacity.coerceIn(0f, 1f))
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program.bindAttributesAndUniforms()
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram?.delete() }
        glProgram = null
    }

    companion object {
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uBrightness;
            uniform float uContrastDelta;
            uniform float uSatDelta;
            uniform float uHighlights;
            uniform float uMidtones;
            uniform float uShadows;
            uniform vec3 uRgbMidOffset;
            uniform float uVignette;
            uniform float uOpacity;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec4 tex = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 rgb = tex.rgb;

                // Tonal lift/midtones/highlights + RGB curve midtone push
                float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                float shadowW = (1.0 - luma) * (1.0 - luma);
                float midW = 4.0 * luma * (1.0 - luma);
                float highW = luma * luma;
                rgb += vec3(uShadows * 0.25 * shadowW + uMidtones * 0.25 * midW + uHighlights * 0.25 * highW);
                rgb += uRgbMidOffset * (rgb * (1.0 - rgb) * 4.0);

                // Keyframed brightness/contrast/saturation delta
                rgb += vec3(uBrightness);
                rgb = (rgb - 0.5) * (1.0 + uContrastDelta) + 0.5;
                float postLuma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(postLuma), rgb, clamp(1.0 + uSatDelta, 0.0, 2.0));

                // Smooth radial vignette
                if (uVignette > 0.01) {
                    float d = distance(vTexSamplingCoord, vec2(0.5, 0.5));
                    float vig = smoothstep(0.32, 0.88, d) * uVignette * 0.85;
                    rgb *= (1.0 - vig);
                }

                rgb = clamp(rgb, 0.0, 1.0);
                gl_FragColor = vec4(rgb * uOpacity, tex.a * uOpacity);
            }
        """
    }
}
