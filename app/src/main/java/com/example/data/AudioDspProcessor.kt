package com.example.data

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Thread-safe mutable parameter holder for real-time 5-band Equalizer and Background Noise Reduction.
 * Read directly by [AudioDspProcessor] on the audio rendering thread so slider drags apply live
 * with zero ExoPlayer teardown or audio glitches.
 */
class AudioDspParams(
    @Volatile var bandGainsDb: FloatArray = floatArrayOf(0f, 0f, 0f, 0f, 0f),
    @Volatile var noiseReductionEnabled: Boolean = false,
    @Volatile var noiseReductionStrength: Float = 0.55f,
    @Volatile var highPassEnabled: Boolean = true,
    @Volatile var voiceEffectId: String = "original",
    @Volatile var voiceEnhancerEnabled: Boolean = false,
    @Volatile var volumeBoost: Float = 1f,
    @Volatile var version: Int = 0,
) {
    fun updateFrom(project: VideoProject) {
        val next = FloatArray(5) { idx ->
            project.eqBandsDb.getOrElse(idx) { 0.0 }.toFloat().coerceIn(-12f, 12f)
        }
        bandGainsDb = next
        noiseReductionEnabled = project.noiseReductionEnabled
        noiseReductionStrength = project.noiseReductionStrength.toFloat().coerceIn(0f, 1f)
        highPassEnabled = project.noiseHighPassEnabled
        voiceEffectId = project.voiceEffectId
        voiceEnhancerEnabled = project.voiceEnhancerEnabled
        volumeBoost = project.audioVolume.toFloat().coerceIn(1f, 2f)
        version += 1
    }

    fun isNeutral(): Boolean {
        if (noiseReductionEnabled && noiseReductionStrength > 0.01f) return false
        if (voiceEffectId != "original") return false
        if (voiceEnhancerEnabled) return false
        if (volumeBoost > 1.02f) return false
        return bandGainsDb.all { abs(it) < 0.1f }
    }
}

/**
 * Real-time Media3 PCM-16 AudioProcessor implementing:
 *  - 5-band RBJ biquad Equalizer (60Hz shelf, 230Hz, 910Hz, 3.6kHz peaking, 12kHz shelf)
 *  - Adaptive soft-knee Background Noise Reduction (RMS expander/gate)
 *  - Optional 85Hz high-pass rumble filter (wind, mic thump, AC hum)
 *  - Real-time Voice FX (Radio bandpass, Robot ring mod, Studio Echo delay line)
 *  - Soft-clip tanh limiter to prevent digital distortion on high EQ boosts
 *
 * Used identically inside ExoPlayer live preview AND Media3 Transformer MP4 export.
 */
@OptIn(UnstableApi::class)
class AudioDspProcessor(
    private val params: AudioDspParams,
) : BaseAudioProcessor() {

    private val bandFreqs = floatArrayOf(60f, 230f, 910f, 3600f, 12000f)
    private var sampleRate = 48000f
    private var channelCount = 2
    private var lastVersion = -1

    // Biquad coefficients: [band][b0, b1, b2, a1, a2]
    private val eqCoeffs = Array(5) { FloatArray(5) { if (it == 0) 1f else 0f } }
    // High-pass filter coefficients [b0, b1, b2, a1, a2]
    private val hpCoeffs = FloatArray(5) { if (it == 0) 1f else 0f }
    // Radio band-pass filter coefficients
    private val radioHpCoeffs = FloatArray(5) { if (it == 0) 1f else 0f }
    private val radioLpCoeffs = FloatArray(5) { if (it == 0) 1f else 0f }

    // Per-channel filter state: [band][channel][x1, x2, y1, y2]
    private var eqStates = Array(5) { Array(2) { FloatArray(4) } }
    private var hpStates = Array(2) { FloatArray(4) }
    private var radioHpStates = Array(2) { FloatArray(4) }
    private var radioLpStates = Array(2) { FloatArray(4) }

    // Echo delay buffer (per-channel circular buffer, ~210ms)
    private var echoBuf = Array(2) { FloatArray(10080) }
    private var echoPos = 0
    private var ringPhase = 0.0

    // Noise reducer smoothed envelope state
    private var envelopeRms = 0f
    private var currentGateGain = 1f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000).toFloat()
        channelCount = inputAudioFormat.channelCount.coerceIn(1, 8)
        eqStates = Array(5) { Array(channelCount) { FloatArray(4) } }
        hpStates = Array(channelCount) { FloatArray(4) }
        radioHpStates = Array(channelCount) { FloatArray(4) }
        radioLpStates = Array(channelCount) { FloatArray(4) }
        val delaySamples = (sampleRate * 0.21f).toInt().coerceIn(512, 48000)
        echoBuf = Array(channelCount) { FloatArray(delaySamples) }
        echoPos = 0
        ringPhase = 0.0
        envelopeRms = 0f
        currentGateGain = 1f
        lastVersion = -1
        recalculateCoefficients()
        return inputAudioFormat
    }

    override fun onFlush() {
        eqStates.forEach { chArr -> chArr.forEach { it.fill(0f) } }
        hpStates.forEach { it.fill(0f) }
        radioHpStates.forEach { it.fill(0f) }
        radioLpStates.forEach { it.fill(0f) }
        echoBuf.forEach { it.fill(0f) }
        echoPos = 0
        ringPhase = 0.0
        envelopeRms = 0f
        currentGateGain = 1f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
        val src = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)

        if (params.version != lastVersion) {
            recalculateCoefficients()
            lastVersion = params.version
        }

        val doNr = params.noiseReductionEnabled && params.noiseReductionStrength > 0.01f
        val doEnhancer = params.voiceEnhancerEnabled
        val volBoost = params.volumeBoost.coerceIn(1f, 2f)
        val doBoost = volBoost > 1.02f
        val doHp = (doNr && params.highPassEnabled) || doEnhancer
        val gains = params.bandGainsDb
        val doEq = gains.any { abs(it) >= 0.1f }
        val voiceFx = params.voiceEffectId
        val doVoiceDsp = voiceFx == "radio" || voiceFx == "robot" || voiceFx == "echo"

        if (!doEq && !doNr && !doVoiceDsp && !doEnhancer && !doBoost) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val strength = params.noiseReductionStrength
        val threshold = 0.008f + strength * 0.072f
        val minFloorGain = 10f.pow((-28f * strength) / 20f).coerceIn(0.04f, 1f)
        val attackCoeff = 0.35f
        val releaseCoeff = 0.012f
        val ringPhaseStep = 2.0 * PI * 112.0 / sampleRate.toDouble()
        val delayLen = echoBuf.firstOrNull()?.size ?: 1

        val sampleCount = remaining / 2
        val frameCount = sampleCount / channelCount

        for (frame in 0 until frameCount) {
            var frameSqSum = 0f
            val frameSamples = FloatArray(channelCount)
            val ringCarrier = if (voiceFx == "robot") {
                val c = sin(ringPhase).toFloat()
                ringPhase += ringPhaseStep
                if (ringPhase > 2.0 * PI) ringPhase -= 2.0 * PI
                c
            } else 1f

            for (ch in 0 until channelCount) {
                var s = src.short / 32768f

                if (doHp) {
                    s = runBiquad(s, hpCoeffs, hpStates[ch])
                }

                if (doEq) {
                    for (b in 0 until 5) {
                        if (abs(gains[b]) >= 0.1f) {
                            s = runBiquad(s, eqCoeffs[b], eqStates[b][ch])
                        }
                    }
                }

                when (voiceFx) {
                    "radio" -> {
                        s = runBiquad(s, radioHpCoeffs, radioHpStates[ch])
                        s = runBiquad(s, radioLpCoeffs, radioLpStates[ch])
                        s = tanh((s * 1.9).toDouble()).toFloat() * 0.92f
                    }
                    "robot" -> {
                        s = s * 0.28f + (s * ringCarrier) * 0.78f
                    }
                    "echo" -> {
                        val buf = echoBuf[ch]
                        val delayed = buf[echoPos]
                        val next = (s + delayed * 0.38f).coerceIn(-1.2f, 1.2f)
                        buf[echoPos] = next
                        s = s * 0.85f + delayed * 0.36f
                    }
                }

                frameSamples[ch] = s
                frameSqSum += s * s
            }
            if (voiceFx == "echo") {
                echoPos = (echoPos + 1) % delayLen
            }

            if (doNr) {
                val frameRms = sqrt(frameSqSum / channelCount)
                envelopeRms += (if (frameRms > envelopeRms) attackCoeff else releaseCoeff) * (frameRms - envelopeRms)
                val targetGain = if (envelopeRms >= threshold) {
                    1f
                } else {
                    val ratio = (envelopeRms / threshold.coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
                    minFloorGain + (1f - minFloorGain) * (ratio * ratio)
                }
                currentGateGain += (if (targetGain > currentGateGain) 0.25f else 0.02f) * (targetGain - currentGateGain)
            } else {
                currentGateGain = 1f
            }

            for (ch in 0 until channelCount) {
                var processed = frameSamples[ch] * currentGateGain
                if (doEnhancer) {
                    processed = tanh((processed * 1.38).toDouble()).toFloat() * 1.06f
                }
                if (doBoost) {
                    processed *= volBoost
                }
                val limited = if (abs(processed) > 0.92f) tanh(processed.toDouble()).toFloat() else processed
                val outShort = (limited.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                outputBuffer.putShort(outShort)
            }
        }

        while (src.remaining() > 0) {
            outputBuffer.put(src.get())
        }

        inputBuffer.position(inputBuffer.limit())
        outputBuffer.flip()
    }

    private fun runBiquad(x: Float, c: FloatArray, st: FloatArray): Float {
        val y = c[0] * x + c[1] * st[0] + c[2] * st[1] - c[3] * st[2] - c[4] * st[3]
        st[1] = st[0]
        st[0] = x
        st[3] = st[2]
        st[2] = y
        return y
    }

    private fun recalculateCoefficients() {
        val gains = params.bandGainsDb
        for (i in 0 until 5) {
            val db = gains.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
            val freq = bandFreqs[i].coerceIn(25f, sampleRate * 0.44f)
            when (i) {
                0 -> writeLowShelf(eqCoeffs[i], freq, db)
                4 -> writeHighShelf(eqCoeffs[i], freq, db)
                else -> writePeaking(eqCoeffs[i], freq, db, q = 1.15f)
            }
        }
        writeHighPass(hpCoeffs, freq = (85f + params.noiseReductionStrength * 35f).coerceIn(60f, 150f))
        writeHighPass(radioHpCoeffs, freq = 340f.coerceAtMost(sampleRate * 0.42f))
        writeLowPass(radioLpCoeffs, freq = 3050f.coerceAtMost(sampleRate * 0.42f))
    }

    private fun writePeaking(out: FloatArray, freq: Float, gainDb: Float, q: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * q)
        val a0 = 1f + alpha / a
        out[0] = (1f + alpha * a) / a0
        out[1] = (-2f * cosW0) / a0
        out[2] = (1f - alpha * a) / a0
        out[3] = (-2f * cosW0) / a0
        out[4] = (1f - alpha / a) / a0
    }

    private fun writeLowShelf(out: FloatArray, freq: Float, gainDb: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2f * sqrt(2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha
        val a0 = (a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha
        out[0] = (a * ((a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha)) / a0
        out[1] = (2f * a * ((a - 1f) - (a + 1f) * cosW0)) / a0
        out[2] = (a * ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha)) / a0
        out[3] = (-2f * ((a - 1f) + (a + 1f) * cosW0)) / a0
        out[4] = ((a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha) / a0
    }

    private fun writeHighShelf(out: FloatArray, freq: Float, gainDb: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2f * sqrt(2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha
        val a0 = (a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha
        out[0] = (a * ((a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha)) / a0
        out[1] = (-2f * a * ((a - 1f) + (a + 1f) * cosW0)) / a0
        out[2] = (a * ((a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha)) / a0
        out[3] = (2f * ((a - 1f) - (a + 1f) * cosW0)) / a0
        out[4] = ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha) / a0
    }

    private fun writeHighPass(out: FloatArray, freq: Float) {
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / sqrt(2f)
        val a0 = 1f + alpha
        out[0] = ((1f + cosW0) / 2f) / a0
        out[1] = (-(1f + cosW0)) / a0
        out[2] = ((1f + cosW0) / 2f) / a0
        out[3] = (-2f * cosW0) / a0
        out[4] = (1f - alpha) / a0
    }

    private fun writeLowPass(out: FloatArray, freq: Float) {
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / sqrt(2f)
        val a0 = 1f + alpha
        out[0] = ((1f - cosW0) / 2f) / a0
        out[1] = (1f - cosW0) / a0
        out[2] = ((1f - cosW0) / 2f) / a0
        out[3] = (-2f * cosW0) / a0
        out[4] = (1f - alpha) / a0
    }
}

