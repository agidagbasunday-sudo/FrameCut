package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiStudioRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

class AiStudioRepository {
    private val transcriptSchema = Schema.obj(
        properties = mapOf(
            "hookLine" to Schema.string(description = "Punchy opening hook caption"),
            "fullText" to Schema.string(description = "Complete timestamped video transcript"),
            "cues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(description = "Timestamp like 00:00"),
                        "text" to Schema.string(description = "Short readable subtitle line"),
                    )
                ),
                description = "3 to 6 sequential subtitle cues"
            ),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 viral hashtags starting with #"
            ),
        )
    )

    private val captionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Platform-tuned engaging video title"),
            "caption" to Schema.string(description = "Concise high-retention post caption"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 hashtags starting with #"
            ),
        )
    )

    private fun transcriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = transcriptSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun captionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryTranscriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = transcriptConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTranscriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = transcriptConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = captionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = captionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryInsightsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackInsightsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAutoTranscript(
        project: VideoProject,
        spokenNotes: String,
        frameBitmap: Bitmap?,
    ): AiTranscriptResult {
        val durationSec = (project.trimmedDurationMs() / 1000L).coerceAtLeast(3L)
        val promptContent = content {
            if (frameBitmap != null) {
                image(frameBitmap)
            }
            text(
                buildString {
                    appendLine("Generate crisp, editable subtitle suggestions for this video.")
                    appendLine("Video title: ${project.title}")
                    appendLine("Trimmed duration: ${durationSec}s | Aspect ratio: ${project.aspectRatio}")
                    appendLine("Color filter: ${StudioCatalog.filterById(project.filterId).label} | Resolution: ${project.resolution}")
                    if (spokenNotes.isNotBlank()) {
                        appendLine("Use these dictated dialogue notes as the authoritative spoken words: $spokenNotes")
                    } else {
                        appendLine("No dialogue transcript was provided. Write scene-based caption suggestions and do not present invented words as verbatim speech.")
                    }
                    appendLine("Produce 4 concise subtitle cues spanning 00:00 to ${formatMmSs(durationSec * 1000L)}, a punchy hookLine, fullText joining the cues with timestamps, and 4 hashtags starting with #.")
                }
            )
        }

        val rawJson = runWithFallback(primaryTranscriptModel, fallbackTranscriptModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                chunk.text?.let { sb.append(it) }
            }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val cuesArray = json.optJSONArray("cues")
        val cues = buildList {
            if (cuesArray != null) {
                for (i in 0 until cuesArray.length()) {
                    val item = cuesArray.optJSONObject(i) ?: continue
                    add(
                        TranscriptCue(
                            timestamp = item.optString("timestamp", "00:00"),
                            text = item.optString("text", ""),
                        )
                    )
                }
            }
        }
        val tagsArray = json.optJSONArray("hashtags")
        val tags = buildList {
            if (tagsArray != null) {
                for (i in 0 until tagsArray.length()) {
                    val tag = tagsArray.optString(i).trim()
                    if (tag.isNotEmpty()) add(if (tag.startsWith("#")) tag else "#$tag")
                }
            }
        }
        return AiTranscriptResult(
            fullText = json.optString("fullText").ifBlank {
                cues.joinToString("\n") { "${it.timestamp} ${it.text}" }
            },
            cues = cues,
            hookLine = json.optString("hookLine"),
            hashtags = tags.take(10),
        )
    }

    suspend fun generatePlatformCaption(
        project: VideoProject,
        platform: PublishPlatform,
    ): AiCaptionResult {
        val prompt = buildString {
            appendLine("Write publish-ready social media metadata tailored for ${platform.label}.")
            appendLine("Project title: ${project.title}")
            appendLine("Format: ${project.aspectRatio}, ${project.resolution} ${project.fps}fps")
            if (!project.transcriptText.isNullOrBlank()) {
                appendLine("Transcript excerpt: ${project.transcriptText.take(600)}")
            }
            appendLine("Return an irresistible title, concise caption with call-to-action, and 5 hashtags starting with #.")
        }

        val rawJson = runWithFallback(primaryCaptionModel, fallbackCaptionModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { sb.append(it) }
            }
            sb.toString()
        }

        val json = JSONObject(rawJson)
        val tagsArray = json.optJSONArray("hashtags")
        val tags = buildList {
            if (tagsArray != null) {
                for (i in 0 until tagsArray.length()) {
                    val tag = tagsArray.optString(i).trim()
                    if (tag.isNotEmpty()) add(if (tag.startsWith("#")) tag else "#$tag")
                }
            }
        }
        return AiCaptionResult(
            title = json.optString("title", project.title),
            caption = json.optString("caption"),
            hashtags = tags.take(8),
        )
    }

    suspend fun streamAnalyticsInsights(
        records: List<AnalyticsRecord>,
        onChunk: (String) -> Unit,
    ): String {
        val summary = records.take(12).joinToString("\n") { r ->
            "- ${r.title} (${r.platform}, ${r.resolution}): ${r.views} views, ${r.likes} likes, ${r.comments} comments, ${r.shares} shares, ${String.format(java.util.Locale.US, "%.1f", r.avgWatchPercent)}% watch completion"
        }
        val prompt = buildString {
            appendLine("You are a concise creator growth strategist inside a mobile video studio app.")
            appendLine("Analyze this creator's real published video analytics:")
            appendLine(summary.ifBlank { "No videos published yet." })
            appendLine("Give 3 crisp, actionable bullet tips on hook pacing, 4K upscaling impact, and which platform to double down on next. Keep total under 110 words.")
        }

        return runWithFallback(primaryInsightsModel, fallbackInsightsModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    companion object {
        fun formatMmSs(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val m = totalSeconds / 60L
            val s = totalSeconds % 60L
            return String.format(java.util.Locale.US, "%02d:%02d", m, s)
        }
    }
}
