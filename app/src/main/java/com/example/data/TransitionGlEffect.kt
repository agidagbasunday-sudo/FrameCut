package com.example.data

import android.content.Context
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
import java.io.IOException

/**
 * GPU-accelerated Media3 GlEffect that bakes Dissolve, Wipe, Iris, Diagonal, Zoom,
 * Spin, and Glitch clip-boundary transitions directly into exported MP4 videos.
 *
 * Uses per-clip elapsed presentation time measured from the first rendered frame so
 * timing stays exact regardless of whether Transformer passes source- or zero-based PTS.
 */
@OptIn(UnstableApi::class)
class TransitionGlEffect(
    private val clipDurationMs: Long,
    private val inTransitionId: String,
    private val inDurationMs: Long,
    private val outTransitionId: String,
    private val outDurationMs: Long,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return TransitionShaderProgram(
            useHdr = useHdr,
            clipDurationMs = clipDurationMs,
            inTransitionId = inTransitionId,
            inDurationMs = inDurationMs,
            outTransitionId = outTransitionId,
            outDurationMs = outDurationMs,
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return (inTransitionId == "cut" || inTransitionId.isBlank()) &&
            (outTransitionId == "cut" || outTransitionId.isBlank())
    }
}

@OptIn(UnstableApi::class)
private class TransitionShaderProgram(
    useHdr: Boolean,
    private val clipDurationMs: Long,
    private val inTransitionId: String,
    private val inDurationMs: Long,
    private val outTransitionId: String,
    private val outDurationMs: Long,
) : BaseGlShaderProgram(useHdr, /* inputTexturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var firstPtsUs: Long = -1L

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstPtsUs < 0L) firstPtsUs = presentationTimeUs
        val elapsedMs = ((presentationTimeUs - firstPtsUs) / 1000L).coerceAtLeast(0L)
        val safeClipMs = clipDurationMs.coerceAtLeast(400L)

        val inHalf = (inDurationMs / 2L).coerceIn(0L, safeClipMs / 2L)
        val outHalf = (outDurationMs / 2L).coerceIn(0L, safeClipMs / 2L)

        val state = when {
            inTransitionId != "cut" && inHalf > 0L && elapsedMs < inHalf -> {
                val p = 0.5f + 0.5f * (elapsedMs.toFloat() / inHalf.toFloat()).coerceIn(0f, 1f)
                TransitionEngine.evaluateFrame(inTransitionId, p)
            }
            outTransitionId != "cut" && outHalf > 0L && elapsedMs > (safeClipMs - outHalf) -> {
                val rem = (safeClipMs - elapsedMs).coerceIn(0L, outHalf)
                val p = 0.5f * (1f - rem.toFloat() / outHalf.toFloat()).coerceIn(0f, 1f)
                TransitionEngine.evaluateFrame(outTransitionId, p)
            }
            else -> TransitionFrameState()
        }

        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uAlpha", state.alpha.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uScale", state.scale.coerceIn(0.4f, 2.5f))
            glProgram.setFloatUniform("uRotRad", Math.toRadians(state.rotationDeg.toDouble()).toFloat())
            glProgram.setFloatsUniform("uShift", floatArrayOf(state.translationXFrac, state.translationYFrac))
            glProgram.setFloatUniform("uDipAlpha", state.dipAlpha.coerceIn(0f, 1f))
            val dc = state.dipColorHex.toInt()
            glProgram.setFloatsUniform(
                "uDipColor",
                floatArrayOf(
                    ((dc shr 16) and 0xFF) / 255f,
                    ((dc shr 8) and 0xFF) / 255f,
                    (dc and 0xFF) / 255f,
                ),
            )
            glProgram.setIntUniform("uWipeType", state.wipeType.ordinal)
            glProgram.setFloatUniform("uWipeProgress", state.wipeProgress.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uGlitch", state.glitchAmount.coerceIn(0f, 1f))

            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (_: GlUtil.GlException) {
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """

        // uWipeType: 0=NONE, 1=LEFT, 2=RIGHT, 3=UP, 4=DOWN, 5=RADIAL, 6=DIAGONAL
        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uAlpha;
            uniform float uScale;
            uniform float uRotRad;
            uniform vec2 uShift;
            uniform float uDipAlpha;
            uniform vec3 uDipColor;
            uniform int uWipeType;
            uniform float uWipeProgress;
            uniform float uGlitch;
            varying vec2 vTexCoord;

            void main() {
                vec2 p = vTexCoord - vec2(0.5) - uShift;
                float c = cos(-uRotRad);
                float s = sin(-uRotRad);
                p = vec2(p.x * c - p.y * s, p.x * s + p.y * c) / max(uScale, 0.25);
                vec2 uv = p + vec2(0.5);

                vec3 col = vec3(0.0);
                if (uv.x >= 0.0 && uv.x <= 1.0 && uv.y >= 0.0 && uv.y <= 1.0) {
                    if (uGlitch > 0.01) {
                        float off = uGlitch * 0.025;
                        float r = texture2D(uTexSampler, vec2(clamp(uv.x + off, 0.0, 1.0), uv.y)).r;
                        float g = texture2D(uTexSampler, uv).g;
                        float b = texture2D(uTexSampler, vec2(clamp(uv.x - off, 0.0, 1.0), uv.y)).b;
                        col = vec3(r, g, b);
                    } else {
                        col = texture2D(uTexSampler, uv).rgb;
                    }
                }

                // Soft wipe masking against cinema black
                float mask = 1.0;
                float edge = 0.035;
                if (uWipeType == 1) {
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, vTexCoord.x);
                } else if (uWipeType == 2) {
                    float t = 1.0 - vTexCoord.x;
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, t);
                } else if (uWipeType == 3) {
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, vTexCoord.y);
                } else if (uWipeType == 4) {
                    float t = 1.0 - vTexCoord.y;
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, t);
                } else if (uWipeType == 5) {
                    float d = length(vTexCoord - vec2(0.5)) / 0.72;
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, d);
                } else if (uWipeType == 6) {
                    float d = (vTexCoord.x + (1.0 - vTexCoord.y)) * 0.5;
                    mask = 1.0 - smoothstep(uWipeProgress - edge, uWipeProgress + edge, d);
                }

                col *= (uAlpha * mask);
                col = mix(col, uDipColor, uDipAlpha);
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
