package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.configuredFirebaseAuth
import com.example.core.configuredGoogleWebClientId
import com.example.core.configureAppCheck
import com.example.data.AudioDspParams
import com.example.data.AudioSynthGenerator
import com.example.data.EditorCatalog
import com.example.data.LiveCatalog
import com.example.data.LiveDestinationStore
import com.example.data.LocalStudioStore
import com.example.data.MediaImporter
import com.example.data.ProjectStatus
import com.example.data.TimelineClip
import com.example.data.VideoExportEngine
import com.example.data.VideoProject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FrameCutVerificationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "framecut_projects.json").delete()
        File(context.filesDir, "framecut_analytics.json").delete()
        File(context.filesDir, "framecut_live_messages.json").delete()
        File(context.filesDir, "framecut_live_destinations.json").delete()
    }

    @Test
    fun `imported video persists and does not revert to sample projects`() = runBlocking {
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val tempVideo = File(mediaDir, "vid_test_real.mp4").apply {
            writeBytes(ByteArray(2048) { it.toByte() })
        }
        val localUri = Uri.fromFile(tempVideo).toString()

        assertTrue(MediaImporter.isReadableUri(context, localUri))
        assertFalse(MediaImporter.isReadableUri(context, "file:///nonexistent/missing.mp4"))

        val clip = TimelineClip(
            id = "clip_real_0",
            sourceUri = localUri,
            title = "Phone Clip",
            sourceDurationMs = 12_500L,
            inMs = 1_000L,
            outMs = 10_500L,
        )
        val project = VideoProject(
            title = "Real Phone Edit",
            sourceUri = localUri,
            durationMs = 12_500L,
            trimStartMs = 1_000L,
            trimEndMs = 10_500L,
            resolution = "1080p",
            fps = 60L,
            isUserImported = true,
            status = ProjectStatus.DRAFT.name,
            clips = listOf(clip),
        )

        val store1 = LocalStudioStore(context)
        val created = store1.createProject(project).getOrThrow()

        // Simulate cold restart with a brand-new LocalStudioStore instance
        val store2 = LocalStudioStore(context)
        val reloaded = store2.observeProjects().first()
        val found = reloaded.firstOrNull { it.id == created.id }

        assertNotNull("Imported project must survive restart", found)
        assertEquals(localUri, found!!.sourceUri)
        assertTrue(found.isUserImported)
        assertEquals(1, found.clips.size)
        assertEquals(1_000L, found.clips.first().inMs)
        assertEquals(10_500L, found.clips.first().outMs)
    }

    @Test
    fun `missing Firebase configuration leaves authentication unavailable without crashing`() {
        configureAppCheck(context, null)
        assertNull(configuredFirebaseAuth(context))
        assertNull(configuredGoogleWebClientId(context))
    }

    @Test
    fun `resolvedClips split and source-relative trim math stay consistent`() {
        val base = VideoProject(
            id = "p1",
            title = "Clip Test",
            sourceUri = "file:///tmp/sample.mp4",
            durationMs = 20_000L,
            trimStartMs = 2_000L,
            trimEndMs = 18_000L,
        )
        val initialClips = base.resolvedClips()
        assertEquals(1, initialClips.size)
        assertEquals(16_000L, initialClips.first().trimmedDurationMs())

        // Split at timeline playhead 6_000ms (source timestamp 2_000 + 6_000 = 8_000ms)
        val c = initialClips.first()
        val cutPoint = c.inMs + 6_000L
        val left = c.copy(id = "left", outMs = cutPoint)
        val right = c.copy(id = "right", inMs = cutPoint)
        val splitProject = base.copy(clips = listOf(left, right))

        val totalTrimmed = splitProject.resolvedClips().sumOf { it.trimmedDurationMs() }
        assertEquals(16_000L, totalTrimmed)

        // Applying Set In at playhead 2_500ms on an already-trimmed single clip advances inMs to 4_500ms
        val alreadyTrimmed = c.copy(inMs = 2_000L, outMs = 18_000L)
        val newIn = (alreadyTrimmed.inMs + 2_500L).coerceIn(0L, alreadyTrimmed.outMs - 300L)
        assertEquals(4_500L, newIn)
        assertEquals(13_500L, alreadyTrimmed.copy(inMs = newIn).trimmedDurationMs())
    }

    @Test
    fun `cutout update clears stale clips and thumbnailPath`() {
        val oldProject = VideoProject(
            id = "vid_1",
            title = "Old Video",
            sourceUri = "file:///tmp/old.mp4",
            thumbnailPath = "/tmp/old_thumb.jpg",
            clips = listOf(
                TimelineClip(
                    id = "c0",
                    sourceUri = "file:///tmp/old.mp4",
                    sourceDurationMs = 10_000L,
                    inMs = 0L,
                    outMs = 10_000L,
                )
            ),
        )
        val cutoutUri = "file:///tmp/cutout.png"
        val updated = oldProject.copy(
            sourceUri = cutoutUri,
            clips = emptyList(),
            thumbnailPath = null,
            isUserImported = true,
            status = ProjectStatus.SYNCED.name,
        )

        assertNull(updated.thumbnailPath)
        assertTrue(updated.clips.isEmpty())
        assertTrue(updated.isUserImported)
        assertEquals(cutoutUri, updated.resolvedClips().first().sourceUri)
    }

    @Test
    fun `export quality presets produce even dimensions and scale bitrate with fps`() {
        val qualities = listOf("720p", "1080p", "1K", "2K", "4K")
        val ratios = listOf("9:16", "16:9", "1:1", "4:5", "21:9")
        for (q in qualities) {
            for (r in ratios) {
                val (w, h) = VideoExportEngine.resolveOutputDimensions(r, q)
                assertTrue("Width must be positive even ($q $r): $w", w > 0 && w % 2 == 0)
                assertTrue("Height must be positive even ($q $r): $h", h > 0 && h % 2 == 0)
            }
            val b24 = VideoExportEngine.resolveTargetBitrateBps(q, 24L)
            val b30 = VideoExportEngine.resolveTargetBitrateBps(q, 30L)
            val b60 = VideoExportEngine.resolveTargetBitrateBps(q, 60L)
            assertTrue("60fps bitrate should exceed 30fps for $q", b60 > b30)
            assertTrue("30fps bitrate should exceed 24fps for $q", b30 > b24)
        }
        val (w4k, h4k) = VideoExportEngine.resolveOutputDimensions("9:16", "4K")
        assertEquals(2160, w4k)
        assertEquals(3840, h4k)
    }

    @Test
    fun `audio synth generator creates a valid RIFF WAVE file`() = runBlocking {
        val preset = EditorCatalog.audioTracks.first()
        val uriStr = AudioSynthGenerator.getOrCreateTrackUri(context, preset)
        val file = File(Uri.parse(uriStr).path!!)

        assertTrue("Synthesized WAV file must exist", file.exists())
        assertTrue("Synthesized WAV file must be > 4096 bytes", file.length() > 4096L)

        val header = ByteArray(12)
        file.inputStream().use { it.read(header) }
        assertEquals("RIFF", String(header, 0, 4))
        assertEquals("WAVE", String(header, 8, 4))
    }

    @Test
    fun `audio dsp params reflect eq noise reduction and voice fx state`() {
        val params = AudioDspParams()
        assertTrue(params.isNeutral())

        val eqProject = VideoProject(eqBandsDb = listOf(4.0, 0.0, 0.0, 2.5, 0.0))
        params.updateFrom(eqProject)
        assertFalse(params.isNeutral())
        assertEquals(4.0f, params.bandGainsDb[0], 0.01f)

        params.updateFrom(VideoProject(noiseReductionEnabled = true, noiseReductionStrength = 0.7))
        assertFalse(params.isNeutral())
        assertTrue(params.noiseReductionEnabled)

        params.updateFrom(VideoProject(voiceEffectId = "robot"))
        assertFalse(params.isNeutral())
        assertEquals("robot", params.voiceEffectId)

        params.updateFrom(VideoProject(voiceEffectId = "original"))
        assertTrue(params.isNeutral())
    }

    @Test
    fun `live destination store persists custom rtmp configuration`() {
        val store = LiveDestinationStore(context)
        val initial = LiveCatalog.defaultDestinations().map { dest ->
            if (dest.id == "custom") {
                dest.copy(
                    serverUrl = "rtmps://ingest.example.com/live",
                    streamKey = "sk_test_12345",
                    enabled = true,
                )
            } else dest
        }

        store.saveAll(
            destinations = initial,
            streamTitle = "Verification Live",
            qualityId = "1080p",
            saveBackup = false,
        )

        val reloaded = LiveDestinationStore(context)
        val custom = reloaded.loadDestinations().first { it.id == "custom" }
        assertEquals("rtmps://ingest.example.com/live", custom.serverUrl)
        assertEquals("sk_test_12345", custom.streamKey)
        assertTrue(custom.enabled)
        assertTrue(custom.hasValidEndpoint())
        assertEquals("Verification Live", reloaded.loadStreamTitle())
        assertEquals("1080p", reloaded.loadQualityId())
        assertFalse(reloaded.loadBackupEnabled())
    }

    @Test
    fun `manifest declares required permissions without broad storage access`() {
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()

        assertTrue(perms.contains(Manifest.permission.INTERNET))
        assertTrue(perms.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertTrue(perms.contains(Manifest.permission.CAMERA))
        assertTrue(perms.contains(Manifest.permission.RECORD_AUDIO))

        // Photo Picker requires zero broad storage permissions
        assertFalse(perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_IMAGES"))
    }

    @Test
    fun `transition library filters dissolve wipe zoom and evaluates peaks cleanly`() {
        val dissolve = com.example.data.TransitionEngine.transitionsForCategory(
            com.example.data.TransitionCategory.DISSOLVE
        )
        val wipe = com.example.data.TransitionEngine.transitionsForCategory(
            com.example.data.TransitionCategory.WIPE
        )
        val zoom = com.example.data.TransitionEngine.transitionsForCategory(
            com.example.data.TransitionCategory.ZOOM
        )
        assertTrue(dissolve.any { it.id == "crossfade" })
        assertTrue(dissolve.any { it.id == "black_fade" })
        assertTrue(wipe.any { it.id == "wipe_left" })
        assertTrue(wipe.any { it.id == "wipe_radial" })
        assertTrue(wipe.any { it.id == "wipe_diagonal" })
        assertTrue(zoom.any { it.id == "whip_zoom" })
        assertTrue(zoom.any { it.id == "zoom_out" })
        assertTrue(zoom.any { it.id == "zoom_bounce" })

        val midDissolve = com.example.data.TransitionEngine.evaluateFrame("crossfade", 0.5f)
        assertTrue("Dissolve should fade at seam", midDissolve.alpha < 0.25f)

        val midWipe = com.example.data.TransitionEngine.evaluateFrame("wipe_left", 0.5f)
        assertEquals(com.example.data.TransitionWipeType.LEFT, midWipe.wipeType)
        assertEquals(0f, midWipe.wipeProgress, 0.05f)

        val midIris = com.example.data.TransitionEngine.evaluateFrame("wipe_radial", 0.75f)
        assertEquals(com.example.data.TransitionWipeType.RADIAL, midIris.wipeType)
        assertTrue("Iris should expand after cut seam", midIris.wipeProgress > 0.5f)

        val outZoom = com.example.data.TransitionEngine.evaluateFrame("whip_zoom", 0.45f)
        assertTrue("Zoom In should scale up approaching cut", outZoom.scale > 1.2f)
    }

    @Test
    fun `transition boundaries detect active window and persist per clip`() = runBlocking {
        val c1 = TimelineClip(
            id = "c1",
            sourceUri = "file:///tmp/a.mp4",
            sourceDurationMs = 5_000L,
            inMs = 0L,
            outMs = 5_000L,
            transitionAfterId = "wipe_radial",
            transitionDurationMs = 600L,
        )
        val c2 = TimelineClip(
            id = "c2",
            sourceUri = "file:///tmp/b.mp4",
            sourceDurationMs = 5_000L,
            inMs = 0L,
            outMs = 5_000L,
            transitionAfterId = "whip_zoom",
            transitionDurationMs = 500L,
        )
        val c3 = TimelineClip(
            id = "c3",
            sourceUri = "file:///tmp/c.mp4",
            sourceDurationMs = 5_000L,
            inMs = 0L,
            outMs = 5_000L,
        )

        val cuts = com.example.data.TransitionEngine.boundaryPositionsMs(listOf(c1, c2, c3))
        assertEquals(listOf(5_000L, 10_000L), cuts)

        val activeFirst = com.example.data.TransitionEngine.detectActiveTransition(
            clips = listOf(c1, c2, c3),
            playheadMs = 4_950L,
            fallbackTransitionId = "crossfade",
        )
        assertNotNull(activeFirst)
        assertEquals(0, activeFirst!!.boundaryIndex)
        assertEquals("wipe_radial", activeFirst.transitionId)

        val activeNone = com.example.data.TransitionEngine.detectActiveTransition(
            clips = listOf(c1, c2, c3),
            playheadMs = 2_000L,
            fallbackTransitionId = "crossfade",
        )
        assertNull(activeNone)

        // Verify per-clip transition persistence across restart
        val store1 = LocalStudioStore(context)
        val created = store1.createProject(
            VideoProject(title = "Transitions Test", clips = listOf(c1, c2, c3))
        ).getOrThrow()
        val reloaded = LocalStudioStore(context).observeProjects().first().first { it.id == created.id }
        assertEquals("wipe_radial", reloaded.clips[0].transitionAfterId)
        assertEquals(600L, reloaded.clips[0].transitionDurationMs)
        assertEquals("whip_zoom", reloaded.clips[1].transitionAfterId)
        assertEquals(500L, reloaded.clips[1].transitionDurationMs)
    }
}
