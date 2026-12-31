package com.example

import android.content.Context
import androidx.media3.common.PlaybackException
import androidx.test.core.app.ApplicationProvider
import com.example.data.MediaImporter
import com.example.data.TimelineClip
import com.example.data.VideoCodecCompatibility
import com.example.ui.components.shouldApplyClipping
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoPlaybackFixTest {

    @Test
    fun `content URIs are preserved verbatim and not converted to filesystem paths`() {
        val contentUriStr = "content://media/picker/0/com.android.providers.media.photopicker/media/1000042"
        val parsed = VideoCodecCompatibility.parseMediaUri(contentUriStr)

        assertNotNull(parsed)
        assertEquals("content", parsed!!.scheme)
        assertEquals(contentUriStr, parsed.toString())
        assertTrue(VideoCodecCompatibility.isContentUri(contentUriStr))
        assertFalse(VideoCodecCompatibility.isContentUri("file:///data/user/0/app/files/media/vid_1.mp4"))
    }

    @Test
    fun `software decoder fallback orders Google and Android SW codecs ahead of hardware codecs`() {
        val codecs = listOf(
            "c2.qti.avc.decoder",
            "OMX.Exynos.avc.dec",
            "c2.android.avc.decoder",
            "OMX.google.h264.decoder",
        )
        val ordered = VideoCodecCompatibility.orderSoftwareFirst(codecs) { it }
        assertEquals(
            listOf(
                "c2.android.avc.decoder",
                "OMX.google.h264.decoder",
                "c2.qti.avc.decoder",
                "OMX.Exynos.avc.dec",
            ),
            ordered,
        )
    }

    @Test
    fun `shouldApplyClipping skips full-length clips and enables clipping only when trimmed`() {
        val fullClip = TimelineClip(
            id = "full",
            sourceUri = "file:///tmp/a.mp4",
            sourceDurationMs = 10_000L,
            inMs = 0L,
            outMs = 10_000L,
        )
        assertFalse(shouldApplyClipping(fullClip))

        val trimmedStart = fullClip.copy(inMs = 1_500L)
        assertTrue(shouldApplyClipping(trimmedStart))

        val trimmedEnd = fullClip.copy(outMs = 8_000L)
        assertTrue(shouldApplyClipping(trimmedEnd))
    }

    @Test
    fun `compatible H264 dimensions clamp oversized resolutions and keep even sizes`() {
        val (w4k, h4k) = VideoCodecCompatibility.selectCompatibleDimensions(3840, 2160, maxLongEdge = 1280)
        assertEquals(1280, w4k)
        assertEquals(720, h4k)

        val (w720, h720) = VideoCodecCompatibility.selectCompatibleDimensions(1280, 720, maxLongEdge = 1280)
        assertEquals(1280, w720)
        assertEquals(720, h720)

        val (wOdd, hOdd) = VideoCodecCompatibility.selectCompatibleDimensions(1081, 1923, maxLongEdge = 1280)
        assertTrue("Width must be even: $wOdd", wOdd % 2 == 0)
        assertTrue("Height must be even: $hOdd", hOdd % 2 == 0)
        assertTrue("Long edge must be <= 1280: $hOdd", maxOf(wOdd, hOdd) <= 1280)
    }

    @Test
    fun `buildDiagnosticReport flags MediaCodecVideoRenderer decoder failures for recovery`() {
        val cause = IllegalStateException("MediaCodecVideoRenderer error, index=0, format=video/mp4, video/avc")
        val ex = PlaybackException(
            "MediaCodecVideoRenderer error, index=0",
            cause,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        )
        val report = VideoCodecCompatibility.buildDiagnosticReport(ex)

        assertTrue(report.isDecoderFailure)
        assertTrue(report.canOfferTranscode)
        assertEquals("ERROR_CODE_DECODER_INIT_FAILED", report.errorCodeName)
        assertTrue(report.causeChain.contains("MediaCodecVideoRenderer"))
        assertTrue(report.userSummary.contains("Convert to H.264"))
    }

    @Test
    fun `buildDiagnosticReport differentiates IO errors from codec failures`() {
        val ex = PlaybackException(
            "File not found",
            null,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        )
        val report = VideoCodecCompatibility.buildDiagnosticReport(ex)

        assertFalse(report.isDecoderFailure)
        assertFalse(report.canOfferTranscode)
        assertEquals("ERROR_CODE_IO_FILE_NOT_FOUND", report.errorCodeName)
    }

    @Test
    fun `inspectMedia handles missing URI safely without crashing or substituting samples`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingUri = "file:///nonexistent/missing_video.mp4"

        assertFalse(MediaImporter.isReadableUri(context, missingUri))
        val inspection = VideoCodecCompatibility.inspectMedia(context, missingUri)
        assertEquals(missingUri, inspection.uriString)
        assertEquals(null, inspection.videoMime)
        assertFalse(inspection.isFormatSupported)
    }
}
