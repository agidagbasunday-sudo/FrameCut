package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class LiveConnectionStatus {
    OFFLINE,
    CONNECTING,
    LIVE,
    ERROR,
}

@Immutable
data class LiveDestinationConfig(
    val id: String,
    val label: String,
    val shortTag: String,
    val defaultServerUrl: String,
    val studioUrl: String,
    val serverUrl: String = defaultServerUrl,
    val streamKey: String = "",
    val enabled: Boolean = false,
    val hint: String = "Paste stream key from your platform live studio",
) {
    fun hasValidEndpoint(): Boolean =
        (serverUrl.trim().startsWith("rtmp://", ignoreCase = true) ||
            serverUrl.trim().startsWith("rtmps://", ignoreCase = true)) &&
            streamKey.trim().isNotEmpty()
}

@Immutable
data class LiveDestinationState(
    val status: LiveConnectionStatus = LiveConnectionStatus.OFFLINE,
    val message: String = "",
    val bytesSent: Long = 0L,
)

@Immutable
data class LiveQualityPreset(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val videoBitrateBps: Int,
    val audioBitrateBps: Int,
)

@Immutable
data class LiveTelemetry(
    val isStreaming: Boolean = false,
    val isConnecting: Boolean = false,
    val elapsedMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val currentFps: Int = 0,
    val audioLevel: Float = 0f,
    val droppedFrames: Int = 0,
    val totalBytesSent: Long = 0L,
    val isRecordingBackup: Boolean = false,
    val backupFilePath: String? = null,
    val destinationStates: Map<String, LiveDestinationState> = emptyMap(),
)

object LiveCatalog {
    val qualityPresets = listOf(
        LiveQualityPreset(
            id = "480p",
            label = "480p",
            width = 480,
            height = 854,
            fps = 24,
            videoBitrateBps = 1_200_000,
            audioBitrateBps = 96_000,
        ),
        LiveQualityPreset(
            id = "720p",
            label = "720p HD",
            width = 720,
            height = 1280,
            fps = 30,
            videoBitrateBps = 2_500_000,
            audioBitrateBps = 128_000,
        ),
        LiveQualityPreset(
            id = "1080p",
            label = "1080p",
            width = 1080,
            height = 1920,
            fps = 30,
            videoBitrateBps = 4_500_000,
            audioBitrateBps = 160_000,
        ),
    )

    fun qualityById(id: String): LiveQualityPreset =
        qualityPresets.firstOrNull { it.id == id } ?: qualityPresets[1]

    fun defaultDestinations(): List<LiveDestinationConfig> = listOf(
        LiveDestinationConfig(
            id = "youtube",
            label = "YouTube Live",
            shortTag = "YT",
            defaultServerUrl = "rtmp://a.rtmp.youtube.com/live2",
            studioUrl = "https://studio.youtube.com/channel/UC/livestreaming",
            enabled = true,
            hint = "YouTube Studio → Go Live → Stream Key",
        ),
        LiveDestinationConfig(
            id = "tiktok",
            label = "TikTok Live",
            shortTag = "TT",
            defaultServerUrl = "rtmps://push-rtmp-l11.tiktokv.com/live",
            studioUrl = "https://livecenter.tiktok.com/producer",
            enabled = false,
            hint = "TikTok LIVE Producer → Server URL & Stream Key",
        ),
        LiveDestinationConfig(
            id = "instagram",
            label = "Instagram Live",
            shortTag = "IG",
            defaultServerUrl = "rtmps://live-upload.instagram.com:443/rtmp/",
            studioUrl = "https://www.instagram.com/live/create/",
            enabled = false,
            hint = "Instagram Live Producer → Stream URL & Key",
        ),
        LiveDestinationConfig(
            id = "facebook",
            label = "Facebook Live",
            shortTag = "FB",
            defaultServerUrl = "rtmps://live-api-s.facebook.com:443/rtmp/",
            studioUrl = "https://www.facebook.com/live/producer/",
            enabled = false,
            hint = "Meta Live Producer → Use Stream Key",
        ),
        LiveDestinationConfig(
            id = "twitch",
            label = "Twitch",
            shortTag = "TW",
            defaultServerUrl = "rtmp://live.twitch.tv/app",
            studioUrl = "https://dashboard.twitch.tv/settings/stream",
            enabled = false,
            hint = "Twitch Dashboard → Primary Stream Key",
        ),
        LiveDestinationConfig(
            id = "custom",
            label = "Custom RTMP",
            shortTag = "RTMP",
            defaultServerUrl = "rtmps://",
            studioUrl = "",
            enabled = false,
            hint = "Any RTMP or RTMPS ingest URL + stream key",
        ),
    )
}

/**
 * Persists user-configured social media RTMP/RTMPS ingest settings privately inside app filesDir.
 */
class LiveDestinationStore(context: Context) {
    private val file = File(context.filesDir, "framecut_live_destinations.json")

    fun loadDestinations(): List<LiveDestinationConfig> {
        val defaults = LiveCatalog.defaultDestinations()
        if (!file.exists()) return defaults
        return try {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("destinations") ?: return defaults
            val savedById = mutableMapOf<String, JSONObject>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                savedById[o.optString("id")] = o
            }
            defaults.map { def ->
                val saved = savedById[def.id] ?: return@map def
                def.copy(
                    serverUrl = saved.optString("serverUrl", def.defaultServerUrl).ifBlank { def.defaultServerUrl },
                    streamKey = saved.optString("streamKey", ""),
                    enabled = saved.optBoolean("enabled", def.enabled),
                )
            }
        } catch (_: Exception) {
            defaults
        }
    }

    fun loadStreamTitle(): String = try {
        if (!file.exists()) "Late Night Studio Live"
        else JSONObject(file.readText()).optString("streamTitle", "Late Night Studio Live")
            .ifBlank { "Late Night Studio Live" }
    } catch (_: Exception) {
        "Late Night Studio Live"
    }

    fun loadQualityId(): String = try {
        if (!file.exists()) "720p"
        else JSONObject(file.readText()).optString("qualityId", "720p").ifBlank { "720p" }
    } catch (_: Exception) {
        "720p"
    }

    fun loadBackupEnabled(): Boolean = try {
        if (!file.exists()) true
        else JSONObject(file.readText()).optBoolean("saveBackup", true)
    } catch (_: Exception) {
        true
    }

    fun saveAll(
        destinations: List<LiveDestinationConfig>,
        streamTitle: String,
        qualityId: String,
        saveBackup: Boolean,
    ) {
        try {
            val arr = JSONArray()
            destinations.forEach { d ->
                arr.put(JSONObject().apply {
                    put("id", d.id)
                    put("serverUrl", d.serverUrl.trim())
                    put("streamKey", d.streamKey.trim())
                    put("enabled", d.enabled)
                })
            }
            val root = JSONObject().apply {
                put("streamTitle", streamTitle.take(120))
                put("qualityId", qualityId)
                put("saveBackup", saveBackup)
                put("destinations", arr)
            }
            file.writeText(root.toString())
        } catch (_: Exception) {
        }
    }
}
