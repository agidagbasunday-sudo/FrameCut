package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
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
 * Thread-safe mutable parameter bag read by the GLSL fragment shader on every rendered frame.
 * Updating these fields while ExoPlayer plays applies Chroma Key adjustments in real time
 * at 60fps without tearing down or re-preparing the video decoder pipeline.
 */
class ChromaKeyParams(
    @Volatile var enabled: Boolean = false,
    @Volatile var keyColorInt: Int = 0xFF00B140.toInt(),
    @Volatile var similarity: Float = 0.28f,
    @Volatile var smoothness: Float = 0.14f,
    @Volatile var spillSuppression: Float = 0.55f,
    @Volatile var bgTopColorInt: Int = 0xFF0A0E16.toInt(),
    @Volatile var bgBottomColorInt: Int = 0xFF182235.toInt(),
) {
    fun updateFrom(project: VideoProject) {
        val (topHex, bottomHex) = resolveChromaBgColors(project)
        enabled = project.chromaKeyEnabled
        keyColorInt = project.chromaKeyColorHex.toInt()
        similarity = project.chromaKeyIntensity.toFloat().coerceIn(0.02f, 0.68f)
        smoothness = project.chromaKeySmoothness.toFloat().coerceIn(0.01f, 0.45f)
        spillSuppression = project.chromaKeySpill.toFloat().coerceIn(0f, 1f)
        bgTopColorInt = topHex.toInt()
        bgBottomColorInt = bottomHex.toInt()
    }

    companion object {
        fun resolveChromaBgColors(project: VideoProject): Pair<Long, Long> {
            return if (project.chromaKeyBgId == "canvas") {
                val c = EditorCatalog.canvasBgById(project.canvasBgId)
                c.startHex to c.endHex
            } else {
                val bg = EditorCatalog.chromaKeyBgById(project.chromaKeyBgId)
                bg.topHex to bg.bottomHex
            }
        }
    }
}

/**
 * GPU-accelerated real-time Chroma Key (green/blue/custom screen) GlEffect shared by both
 * ExoPlayer live preview and Media3 Transformer MP4 export for WYSIWYG parity.
 */
@OptIn(UnstableApi::class)
class ChromaKeyGlEffect(
    private val params: ChromaKeyParams,
    private val bgImageUri: String? = null,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(context, useHdr, params, bgImageUri)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return !params.enabled
    }
}

@OptIn(UnstableApi::class)
private class ChromaKeyShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val params: ChromaKeyParams,
    bgImageUri: String?,
) : BaseGlShaderProgram(useHdr, /* inputTexturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private val bgTexId: Int
    private val hasBgImage: Boolean

    init {
        val loadedBg = loadBackgroundBitmap(context, bgImageUri)
        if (loadedBg != null) {
            bgTexId = uploadTexture(loadedBg)
            hasBgImage = bgTexId != 0
            loadedBg.recycle()
        } else {
            bgTexId = 0
            hasBgImage = false
        }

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
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setSamplerTexIdUniform(
                "uBgSampler",
                if (hasBgImage) bgTexId else inputTexId,
                /* texUnitIndex= */ 1,
            )

            val k = params.keyColorInt
            val bt = params.bgTopColorInt
            val bb = params.bgBottomColorInt

            glProgram.setFloatsUniform(
                "uKeyColor",
                floatArrayOf(Color.red(k) / 255f, Color.green(k) / 255f, Color.blue(k) / 255f),
            )
            glProgram.setFloatsUniform(
                "uBgTopColor",
                floatArrayOf(Color.red(bt) / 255f, Color.green(bt) / 255f, Color.blue(bt) / 255f),
            )
            glProgram.setFloatsUniform(
                "uBgBottomColor",
                floatArrayOf(Color.red(bb) / 255f, Color.green(bb) / 255f, Color.blue(bb) / 255f),
            )
            glProgram.setFloatUniform("uEnabled", if (params.enabled) 1f else 0f)
            glProgram.setFloatUniform("uSimilarity", params.similarity)
            glProgram.setFloatUniform("uSmoothness", params.smoothness.coerceAtLeast(0.01f))
            glProgram.setFloatUniform("uSpill", params.spillSuppression)
            glProgram.setFloatUniform("uHasBgImage", if (hasBgImage) 1f else 0f)

            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            Log.w(TAG, "Failed deleting ChromaKey GlProgram", e)
        }
        if (bgTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(bgTexId), 0)
        }
    }

    private fun uploadTexture(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texId
    }

    private fun loadBackgroundBitmap(context: Context, uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sample > 1280) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to decode Chroma Key background image", e)
            null
        }
    }

    companion object {
        private const val TAG = "ChromaKeyGlEffect"

        private val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(
                    aFramePosition.x * 0.5 + 0.5,
                    aFramePosition.y * 0.5 + 0.5
                );
            }
        """.trimIndent()

        /**
         * Industry-standard YCbCr chroma-key fragment shader with:
         * - Color-distance keying for saturated screens (green/blue/cyan/magenta)
         * - Automatic luma-distance keying for neutral screens (white/black)
         * - Feathered anti-aliased edge transition
         * - Green/blue halo spill suppression
         * - Replacement background photo or studio gradient compositing
         */
        private val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexSamplingCoord;
            uniform sampler2D uTexSampler;
            uniform sampler2D uBgSampler;
            uniform vec3 uKeyColor;
            uniform vec3 uBgTopColor;
            uniform vec3 uBgBottomColor;
            uniform float uEnabled;
            uniform float uSimilarity;
            uniform float uSmoothness;
            uniform float uSpill;
            uniform float uHasBgImage;

            vec3 rgbToYCbCr(vec3 c) {
                float y  =  0.299 * c.r + 0.587 * c.g + 0.114 * c.b;
                float cb = -0.168736 * c.r - 0.331264 * c.g + 0.5 * c.b + 0.5;
                float cr =  0.5 * c.r - 0.418688 * c.g - 0.081312 * c.b + 0.5;
                return vec3(y, cb, cr);
            }

            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                if (uEnabled < 0.5) {
                    gl_FragColor = src;
                    return;
                }

                vec3 rgb = src.rgb;
                vec3 keyYuv = rgbToYCbCr(uKeyColor);
                vec3 pixYuv = rgbToYCbCr(rgb);

                // Detect neutral screens (black / white) vs chromatic screens (green / blue / etc.)
                float keyChromaMag = length(keyYuv.yz - vec2(0.5, 0.5));
                float dist;
                if (keyChromaMag < 0.06) {
                    dist = abs(pixYuv.x - keyYuv.x);
                } else {
                    float chromaDist = distance(pixYuv.yz, keyYuv.yz);
                    float lumaBias = abs(pixYuv.x - keyYuv.x) * 0.12;
                    dist = chromaDist + lumaBias;
                }

                float alpha = smoothstep(uSimilarity, uSimilarity + uSmoothness, dist);

                // Spill suppression reduces colored fringe halo on hair & skin edges
                if (uSpill > 0.01 && keyChromaMag >= 0.06) {
                    float spillZone = 1.0 - smoothstep(uSimilarity, uSimilarity + uSmoothness * 2.4 + 0.08, dist);
                    float maxRB = max(rgb.r, rgb.b);
                    float maxRG = max(rgb.r, rgb.g);
                    if (uKeyColor.g >= uKeyColor.r && uKeyColor.g >= uKeyColor.b) {
                        float excessG = max(0.0, rgb.g - maxRB);
                        rgb.g -= excessG * uSpill * (0.45 + 0.55 * spillZone);
                    } else if (uKeyColor.b >= uKeyColor.r && uKeyColor.b >= uKeyColor.g) {
                        float excessB = max(0.0, rgb.b - maxRG);
                        rgb.b -= excessB * uSpill * (0.45 + 0.55 * spillZone);
                    }
                    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                    rgb = mix(rgb, vec3(luma), spillZone * uSpill * 0.25);
                }

                // Sample replacement background (custom image or smooth 2-stop studio gradient)
                vec3 bg;
                if (uHasBgImage > 0.5) {
                    vec2 bgUv = vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y);
                    bg = texture2D(uBgSampler, bgUv).rgb;
                } else {
                    bg = mix(uBgBottomColor, uBgTopColor, vTexSamplingCoord.y);
                }

                vec3 outRgb = mix(bg, rgb, alpha);
                gl_FragColor = vec4(outRgb, 1.0);
            }
        """.trimIndent()
    }
}
