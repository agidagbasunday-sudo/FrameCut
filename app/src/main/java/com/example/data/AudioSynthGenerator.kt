package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates real, seamless looping 16-bit PCM WAV files in cacheDir for every
 * FrameCut Studio Sound Preset so tapping a preset actually plays real music
 * in the editor preview and mixes cleanly into exported MP4s.
 */
object AudioSynthGenerator {
    private const val SAMPLE_RATE = 44100
    private const val DIR_NAME = "studio_beats"

    suspend fun getOrCreateTrackUri(
        context: Context,
        preset: AudioTrackPreset,
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val file = File(dir, "preset_${preset.id}_v1.wav")
        if (file.exists() && file.length() > 4096L) {
            return@withContext Uri.fromFile(file).toString()
        }

        val beatSec = 60.0 / preset.bpm.coerceIn(60, 180)
        // 4 bars (16 beats) for seamless musical looping
        val totalBeats = 16
        val durationSec = beatSec * totalBeats
        val totalSamples = (durationSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)

        val pattern = chordProfileFor(preset.id)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val beatPos = t / beatSec
            val beatIdx = beatPos.toInt()
            val beatFrac = beatPos - beatIdx
            val barIdx = (beatIdx / 4) % pattern.size
            val rootHz = pattern[barIdx]

            var sample = 0.0

            // Kick drum (beats 0, 2 or four-on-the-floor for energetic presets)
            val kickHit = when (preset.id) {
                "neon_synth", "beat_punch" -> true
                "phonk_drop" -> (beatIdx % 4 == 0 || beatIdx % 4 == 2 || (beatIdx % 4 == 3 && beatFrac > 0.5))
                "epic_rise" -> (beatIdx % 4 == 0)
                else -> (beatIdx % 4 == 0 || beatIdx % 4 == 2)
            }
            if (kickHit) {
                val kt = if (preset.id == "phonk_drop" && beatIdx % 4 == 3) (beatFrac - 0.5) * beatSec else beatFrac * beatSec
                if (kt >= 0.0 && kt < 0.24) {
                    val kickEnv = exp(-kt * 16.0)
                    val pitch = 48.0 + 115.0 * exp(-kt * 30.0)
                    sample += sin(2.0 * PI * pitch * kt) * kickEnv * when (preset.id) {
                        "phonk_drop" -> 0.58
                        "acoustic_reel" -> 0.28
                        else -> 0.44
                    }
                }
            }

            // Snare / clap on backbeats (1, 3)
            if (beatIdx % 4 == 1 || beatIdx % 4 == 3) {
                val st = beatFrac * beatSec
                if (st < 0.16 && preset.id != "epic_rise") {
                    val env = exp(-st * 26.0)
                    val noise = pseudoNoise(i)
                    val body = sin(2.0 * PI * 190.0 * st) * exp(-st * 34.0)
                    sample += (noise * 0.22 + body * 0.18) * env
                }
            }

            // Hi-hat ticks on eighth notes
            val eighthFrac = (beatPos * 2.0) - (beatPos * 2.0).toInt()
            val ht = eighthFrac * (beatSec * 0.5)
            if (ht < 0.045 && preset.id != "epic_rise") {
                val hatEnv = exp(-ht * 70.0)
                val hatAmp = if (preset.id == "lofi_drift") 0.055 else 0.095
                sample += pseudoNoise(i * 3 + 17) * hatEnv * hatAmp
            }

            // Sub/bassline following bar root
            val bassWave = when (preset.id) {
                "phonk_drop" -> tanh(sin(2.0 * PI * rootHz * 0.5 * t) * 2.4) * 0.30
                "neon_synth" -> ((sin(2.0 * PI * rootHz * 0.5 * t) + 0.35 * sin(4.0 * PI * rootHz * 0.5 * t)) * 0.22)
                else -> sin(2.0 * PI * rootHz * 0.5 * t) * 0.22
            }
            val bassEnv = (0.55 + 0.45 * exp(-beatFrac * 3.2))
            sample += bassWave * bassEnv

            // Musical chord pad / pluck / arp
            val chordGain = when (preset.id) {
                "lofi_drift" -> 0.11 * (0.65 + 0.35 * sin(2.0 * PI * 0.5 * t))
                "epic_rise" -> 0.15 * (0.5 + 0.5 * (t / durationSec))
                "acoustic_reel" -> 0.13 * exp(-((beatPos * 2.0) % 1.0) * 5.0)
                else -> 0.10 * exp(-beatFrac * 2.6)
            }
            val triad = sin(2.0 * PI * rootHz * t) +
                0.7 * sin(2.0 * PI * rootHz * 1.189 * t) +
                0.6 * sin(2.0 * PI * rootHz * 1.498 * t)
            sample += triad * chordGain * 0.65

            // Arpeggio top line for lively presets
            if (preset.id == "neon_synth" || preset.id == "beat_punch" || preset.id == "phonk_drop") {
                val step = ((beatPos * 2.0).toInt()) % 4
                val ratios = doubleArrayOf(1.0, 1.189, 1.498, 2.0)
                val arpFreq = rootHz * 2.0 * ratios[step]
                val at = ((beatPos * 2.0) % 1.0) * (beatSec * 0.5)
                val arpEnv = exp(-at * 11.0)
                val arpGain = if (preset.id == "phonk_drop") 0.085 else 0.075
                sample += sin(2.0 * PI * arpFreq * t) * arpEnv * arpGain
            }

            // Soft 25ms crossfade at loop boundaries for zero click
            val edgeFadeSamples = (SAMPLE_RATE * 0.025).toInt()
            val fade = when {
                i < edgeFadeSamples -> i.toDouble() / edgeFadeSamples
                i > totalSamples - edgeFadeSamples -> (totalSamples - i).toDouble() / edgeFadeSamples
                else -> 1.0
            }

            val limited = tanh(sample * 1.15) * fade
            pcm[i] = (limited.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
        }

        writeWav(file, pcm, SAMPLE_RATE, channels = 1)
        Uri.fromFile(file).toString()
    }

    suspend fun getOrCreateSfxUri(
        context: Context,
        sfx: SfxPreset,
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "studio_sfx").apply { mkdirs() }
        val file = File(dir, "sfx_${sfx.id}_v1.wav")
        if (file.exists() && file.length() > 1024L) {
            return@withContext Uri.fromFile(file).toString()
        }

        val totalSamples = (sfx.durationSec.coerceIn(0.12f, 3.0f) * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / totalSamples.coerceAtLeast(1)
            val s = when (sfx.id) {
                "whoosh" -> {
                    val env = sin(PI * progress).let { it * it }
                    val sweep = sin(2.0 * PI * (180.0 + 950.0 * progress) * t) * 0.16
                    (pseudoNoise(i * 7 + 3) * 0.55 + sweep) * env
                }
                "whip" -> {
                    val env = exp(-t * 10.0) * sin(PI * progress)
                    val tone = sin(2.0 * PI * (2400.0 - 1900.0 * progress) * t) * 0.35
                    (pseudoNoise(i * 11 + 5) * 0.45 + tone) * env * 1.4
                }
                "riser" -> {
                    val env = (progress * progress) * (1.0 - (progress - 0.94).coerceAtLeast(0.0) / 0.06)
                    val freq = 110.0 + 1650.0 * (progress * progress)
                    (sin(2.0 * PI * freq * t) * 0.42 + pseudoNoise(i * 3) * 0.25) * env
                }
                "pop" -> {
                    val env = exp(-t * 28.0)
                    val freq = 220.0 + 520.0 * exp(-t * 36.0)
                    sin(2.0 * PI * freq * t) * env * 0.85
                }
                "bubble" -> {
                    val env = sin(PI * progress) * exp(-t * 10.0)
                    val freq = 320.0 + 680.0 * progress
                    sin(2.0 * PI * freq * t) * env * 0.9
                }
                "ding" -> {
                    val env = exp(-t * 4.5)
                    (sin(2.0 * PI * 1318.5 * t) * 0.65 + sin(2.0 * PI * 2637.0 * t) * 0.25) * env
                }
                "chime" -> {
                    val env = exp(-t * 3.8)
                    val note = when {
                        progress < 0.25 -> 1046.5
                        progress < 0.5 -> 1318.5
                        progress < 0.75 -> 1568.0
                        else -> 2093.0
                    }
                    (sin(2.0 * PI * note * t) + 0.3 * sin(2.0 * PI * note * 2.0 * t)) * env * 0.55
                }
                "boom" -> {
                    val env = exp(-t * 3.6)
                    val freq = 42.0 + 110.0 * exp(-t * 18.0)
                    tanh(sin(2.0 * PI * freq * t) * env * 2.1) * 0.85
                }
                "bass_drop" -> {
                    val env = exp(-t * 2.2)
                    val freq = 180.0 * exp(-t * 3.5) + 34.0
                    tanh(sin(2.0 * PI * freq * t) * 1.9) * env * 0.88
                }
                "click" -> {
                    val env = exp(-t * 58.0)
                    (pseudoNoise(i * 19) * 0.5 + sin(2.0 * PI * 2400.0 * t) * 0.45) * env
                }
                "shutter" -> {
                    val first = if (t < 0.06) exp(-t * 60.0) else 0.0
                    val second = if (t in 0.08..0.18) exp(-(t - 0.08) * 55.0) else 0.0
                    (pseudoNoise(i * 13) * 0.7 + sin(2.0 * PI * 900.0 * t) * 0.25) * (first + second * 0.8)
                }
                else -> { // glitch_zap
                    val env = exp(-t * 8.5)
                    val step = ((t * 60.0).toInt() % 5) + 1
                    (sin(2.0 * PI * (180.0 * step) * t) * 0.5 + pseudoNoise(i * 29) * 0.35) * env
                }
            }
            val limited = tanh(s * 1.15)
            pcm[i] = (limited.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
        }

        writeWav(file, pcm, SAMPLE_RATE, channels = 1)
        Uri.fromFile(file).toString()
    }

    private fun chordProfileFor(id: String): DoubleArray = when (id) {
        "lofi_drift" -> doubleArrayOf(174.61, 164.81, 146.83, 130.81) // F - Em - Dm - C
        "phonk_drop" -> doubleArrayOf(110.00, 110.00, 130.81, 98.00)  // Am - Am - C - G
        "neon_synth" -> doubleArrayOf(130.81, 110.00, 174.61, 196.00) // C - Am - F - G
        "acoustic_reel" -> doubleArrayOf(196.00, 146.83, 164.81, 130.81) // G - D - Em - C
        "epic_rise" -> doubleArrayOf(146.83, 116.54, 174.61, 130.81)  // Dm - Bb - F - C
        else -> doubleArrayOf(146.83, 196.00, 164.81, 130.81)         // Beat Punch
    }

    private fun pseudoNoise(seed: Int): Double {
        var x = seed * 374761393 + 668265263
        x = (x xor (x shr 13)) * 1274126177
        x = x xor (x shr 16)
        return ((x and 0xFFFF) / 32768.0) - 1.0
    }

    private fun writeWav(file: File, pcm: ShortArray, sampleRate: Int, channels: Int) {
        val dataSize = pcm.size * 2
        val byteRate = sampleRate * channels * 2
        val header = ByteArrayOutputStream(44).apply {
            write("RIFF".toByteArray())
            writeIntLe(this, 36 + dataSize)
            write("WAVE".toByteArray())
            write("fmt ".toByteArray())
            writeIntLe(this, 16)
            writeShortLe(this, 1) // PCM
            writeShortLe(this, channels)
            writeIntLe(this, sampleRate)
            writeIntLe(this, byteRate)
            writeShortLe(this, channels * 2)
            writeShortLe(this, 16)
            write("data".toByteArray())
            writeIntLe(this, dataSize)
        }.toByteArray()

        FileOutputStream(file).use { out ->
            out.write(header)
            val buf = ByteArray(dataSize)
            var p = 0
            for (s in pcm) {
                val v = s.toInt()
                buf[p++] = (v and 0xFF).toByte()
                buf[p++] = ((v shr 8) and 0xFF).toByte()
            }
            out.write(buf)
        }
    }

    private fun writeIntLe(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }

    private fun writeShortLe(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
