package com.example.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Real-time live broadcast engine that captures live camera frames (from CameraX ImageAnalysis)
 * and microphone PCM (via AudioRecord), hardware-encodes H.264 + AAC via MediaCodec,
 * fans out simultaneously to every enabled RTMP/RTMPS social media platform, and optionally
 * saves a local backup MP4 into Movies/FrameCut.
 */
class LiveBroadcastEngine(
    private val context: Context,
) {
    private val _telemetry = MutableStateFlow(LiveTelemetry())
    val telemetry: StateFlow<LiveTelemetry> = _telemetry.asStateFlow()

    private var scope: CoroutineScope? = null
    private val running = AtomicBoolean(false)
    @Volatile var micMuted: Boolean = false
    @Volatile var useFrontCamera: Boolean = true

    private var quality: LiveQualityPreset = LiveCatalog.qualityById("720p")
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var audioRecord: AudioRecord? = null

    private var spsBytes: ByteArray? = null
    private var ppsBytes: ByteArray? = null
    private var aacConfigBytes: ByteArray? = null

    private var startNs: Long = 0L
    private val lastFrameSubmitNs = AtomicLong(0L)
    private val encodedFrames = AtomicInteger(0)
    private val droppedFrames = AtomicInteger(0)
    private val windowBytes = AtomicLong(0L)
    private val totalBytes = AtomicLong(0L)
    @Volatile private var latestAudioLevel = 0f

    private var saveBackup = false
    private var muxer: MediaMuxer? = null
    private var backupFile: File? = null
    private var muxerVideoTrack = -1
    private var muxerAudioTrack = -1
    private var muxerStarted = false
    private val muxerLock = Any()

    private class DestWorker(
        val config: LiveDestinationConfig,
        val client: RtmpClient,
        val queue: LinkedBlockingQueue<Packet> = LinkedBlockingQueue(120),
    )

    private sealed class Packet {
        data class VideoConfig(val sps: ByteArray, val pps: ByteArray) : Packet()
        data class VideoFrame(val data: ByteArray, val keyFrame: Boolean, val tsMs: Int) : Packet()
        data class AudioConfig(val asc: ByteArray) : Packet()
        data class AudioFrame(val data: ByteArray, val tsMs: Int) : Packet()
    }

    private val workers = mutableListOf<DestWorker>()
    private val workerLock = Any()

    fun isRunning(): Boolean = running.get()

    fun start(
        destinations: List<LiveDestinationConfig>,
        preset: LiveQualityPreset,
        recordBackupMp4: Boolean,
        frontCamera: Boolean,
        onStatusEvent: (String) -> Unit,
    ) {
        if (running.getAndSet(true)) return
        quality = preset
        saveBackup = recordBackupMp4
        useFrontCamera = frontCamera
        spsBytes = null
        ppsBytes = null
        aacConfigBytes = null
        encodedFrames.set(0)
        droppedFrames.set(0)
        windowBytes.set(0L)
        totalBytes.set(0L)
        latestAudioLevel = 0f
        startNs = System.nanoTime()

        val activeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = activeScope

        val validDests = destinations.filter { it.enabled && it.hasValidEndpoint() }
        val initStates = destinations.filter { it.enabled }.associate { d ->
            d.id to if (d.hasValidEndpoint()) {
                LiveDestinationState(LiveConnectionStatus.CONNECTING, "Connecting…")
            } else {
                LiveDestinationState(LiveConnectionStatus.ERROR, "Missing RTMP URL or stream key")
            }
        }
        _telemetry.value = LiveTelemetry(
            isStreaming = false,
            isConnecting = validDests.isNotEmpty(),
            isRecordingBackup = recordBackupMp4,
            destinationStates = initStates,
        )

        activeScope.launch {
            try {
                if (saveBackup) initBackupMuxer()
                initVideoEncoder(preset)
                initAudioCaptureAndEncoder(preset)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize live encoders", e)
                onStatusEvent("Live encoder error: ${e.localizedMessage ?: "device busy"}")
                stop()
                return@launch
            }

            // Connect every valid RTMP/RTMPS destination concurrently
            validDests.forEach { cfg ->
                launch {
                    val client = RtmpClient(cfg.id, cfg.serverUrl, cfg.streamKey)
                    val worker = DestWorker(cfg, client)
                    try {
                        client.connect(
                            width = preset.width,
                            height = preset.height,
                            fps = preset.fps,
                            videoBitrateKbps = preset.videoBitrateBps / 1000,
                            audioBitrateKbps = preset.audioBitrateBps / 1000,
                        )
                        if (!running.get()) {
                            client.close()
                            return@launch
                        }
                        synchronized(workerLock) { workers.add(worker) }
                        // Immediately prime sequence headers if encoders already produced them
                        val sps = spsBytes
                        val pps = ppsBytes
                        if (sps != null && pps != null) {
                            worker.queue.offer(Packet.VideoConfig(sps, pps))
                        }
                        val asc = aacConfigBytes
                        if (asc != null) {
                            worker.queue.offer(Packet.AudioConfig(asc))
                        }
                        updateDestState(cfg.id, LiveDestinationState(LiveConnectionStatus.LIVE, "LIVE"))
                        onStatusEvent("${cfg.label} is now LIVE!")
                        pumpWorkerLoop(worker)
                    } catch (e: Exception) {
                        Log.w(TAG, "[${cfg.id}] RTMP error", e)
                        client.close()
                        synchronized(workerLock) { workers.remove(worker) }
                        updateDestState(
                            cfg.id,
                            LiveDestinationState(
                                LiveConnectionStatus.ERROR,
                                e.localizedMessage?.take(60) ?: "Connection failed",
                            ),
                        )
                    }
                }
            }

            // Start encoder drain & audio loops
            launch { drainVideoEncoderLoop() }
            launch { captureAndDrainAudioLoop() }
            launch { telemetryTickerLoop(validDests.isEmpty()) }
        }
    }

    /**
     * Feeds a live CameraX ImageAnalysis frame into the hardware H.264 encoder.
     * Safe to invoke from CameraX executor; always closes [imageProxy].
     */
    fun onCameraFrame(imageProxy: ImageProxy) {
        try {
            if (!running.get()) return
            val encoder = videoEncoder ?: return
            val minIntervalNs = 1_000_000_000L / quality.fps.coerceIn(15, 60)
            val nowNs = System.nanoTime()
            if (nowNs - lastFrameSubmitNs.get() < minIntervalNs * 8 / 10) return
            lastFrameSubmitNs.set(nowNs)

            val inIndex = encoder.dequeueInputBuffer(0L)
            if (inIndex < 0) {
                droppedFrames.incrementAndGet()
                return
            }
            val inBuf = encoder.getInputBuffer(inIndex) ?: return
            val outW = quality.width
            val outH = quality.height
            val nv12 = yuv420ToScaledRotatedNv12(
                imageProxy = imageProxy,
                targetW = outW,
                targetH = outH,
                mirrorX = useFrontCamera,
            )
            inBuf.clear()
            if (nv12.size <= inBuf.capacity()) {
                inBuf.put(nv12)
                val ptsUs = ((nowNs - startNs) / 1000L).coerceAtLeast(0L)
                encoder.queueInputBuffer(inIndex, 0, nv12.size, ptsUs, 0)
            } else {
                encoder.queueInputBuffer(inIndex, 0, 0, 0L, 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Frame encode skipped", e)
        } finally {
            imageProxy.close()
        }
    }

    fun stop(): String? {
        if (!running.getAndSet(false)) return null
        val savedBackupPath = backupFile?.absolutePath
        val activeScope = scope
        scope = null

        synchronized(workerLock) {
            workers.forEach { w -> w.client.close() }
            workers.clear()
        }
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null

        try {
            videoEncoder?.stop()
        } catch (_: Exception) {
        }
        try {
            videoEncoder?.release()
        } catch (_: Exception) {
        }
        videoEncoder = null

        try {
            audioEncoder?.stop()
        } catch (_: Exception) {
        }
        try {
            audioEncoder?.release()
        } catch (_: Exception) {
        }
        audioEncoder = null

        val publishedBackup = finalizeBackupMuxer()
        activeScope?.cancel()

        _telemetry.value = _telemetry.value.copy(
            isStreaming = false,
            isConnecting = false,
            bitrateKbps = 0,
            currentFps = 0,
            audioLevel = 0f,
            isRecordingBackup = false,
            backupFilePath = publishedBackup ?: savedBackupPath,
            destinationStates = _telemetry.value.destinationStates.mapValues { (_, st) ->
                if (st.status == LiveConnectionStatus.LIVE || st.status == LiveConnectionStatus.CONNECTING) {
                    st.copy(status = LiveConnectionStatus.OFFLINE, message = "Ended")
                } else st
            },
        )
        return publishedBackup ?: savedBackupPath
    }

    private fun initVideoEncoder(preset: LiveQualityPreset) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, preset.width, preset.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
            setInteger(MediaFormat.KEY_BIT_RATE, preset.videoBitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, preset.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2) // keyframe every 2s per YouTube/Twitch/IG requirements
        }
        videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
    }

    @SuppressLint("MissingPermission")
    private fun initAudioCaptureAndEncoder(preset: LiveQualityPreset) {
        val sampleRate = 44100
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096)
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        ).apply {
            if (state == AudioRecord.STATE_INITIALIZED) startRecording()
        }
        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, preset.audioBitrateBps)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
    }

    private fun initBackupMuxer() {
        val dir = File(context.cacheDir, "live_backups").apply { mkdirs() }
        val file = File(dir, "FrameCut_Live_${System.currentTimeMillis()}.mp4")
        backupFile = file
        muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxerVideoTrack = -1
        muxerAudioTrack = -1
        muxerStarted = false
    }

    private fun tryStartMuxer() {
        synchronized(muxerLock) {
            val m = muxer ?: return
            if (!muxerStarted && muxerVideoTrack >= 0 && muxerAudioTrack >= 0) {
                try {
                    m.start()
                    muxerStarted = true
                } catch (e: Exception) {
                    Log.w(TAG, "Muxer start skipped", e)
                }
            }
        }
    }

    private fun finalizeBackupMuxer(): String? {
        val file = backupFile
        synchronized(muxerLock) {
            val m = muxer
            muxer = null
            if (m != null && muxerStarted) {
                try {
                    m.stop()
                } catch (_: Exception) {
                }
            }
            try {
                m?.release()
            } catch (_: Exception) {
            }
            muxerStarted = false
        }
        if (file == null || !file.exists() || file.length() < 1024L) return null
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FrameCut")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Backup gallery publish warning", e)
            file.absolutePath
        }
    }

    private fun drainVideoEncoderLoop() {
        val info = MediaCodec.BufferInfo()
        while (running.get()) {
            val encoder = videoEncoder ?: break
            val idx = try {
                encoder.dequeueOutputBuffer(info, 15_000L)
            } catch (_: Exception) {
                break
            }
            when {
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val fmt = encoder.outputFormat
                    val sps = fmt.getByteBuffer("csd-0")?.let { byteArrayFromBuffer(it) }
                    val pps = fmt.getByteBuffer("csd-1")?.let { byteArrayFromBuffer(it) }
                    if (sps != null && pps != null) {
                        spsBytes = sps
                        ppsBytes = pps
                        broadcastPacket(Packet.VideoConfig(sps, pps))
                    }
                    synchronized(muxerLock) {
                        if (muxer != null && muxerVideoTrack < 0) {
                            muxerVideoTrack = muxer!!.addTrack(fmt)
                            tryStartMuxer()
                        }
                    }
                }
                idx >= 0 -> {
                    val buf = encoder.getOutputBuffer(idx)
                    if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        val bytes = ByteArray(info.size)
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        buf.get(bytes)
                        val isKey = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                        val tsMs = (info.presentationTimeUs / 1000L).toInt().coerceAtLeast(0)
                        encodedFrames.incrementAndGet()
                        windowBytes.addAndGet(bytes.size.toLong())
                        totalBytes.addAndGet(bytes.size.toLong())
                        broadcastPacket(Packet.VideoFrame(bytes, isKey, tsMs))

                        synchronized(muxerLock) {
                            if (muxerStarted && muxerVideoTrack >= 0) {
                                try {
                                    val dup = ByteBuffer.wrap(bytes)
                                    muxer?.writeSampleData(muxerVideoTrack, dup, info)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                    encoder.releaseOutputBuffer(idx, false)
                }
            }
        }
    }

    private fun captureAndDrainAudioLoop() {
        val pcmBuf = ByteArray(2048)
        val info = MediaCodec.BufferInfo()
        while (running.get()) {
            val rec = audioRecord
            val enc = audioEncoder ?: break
            if (rec != null && rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = rec.read(pcmBuf, 0, pcmBuf.size)
                if (read > 0) {
                    val level = if (micMuted) 0f else computeRmsLevel(pcmBuf, read)
                    latestAudioLevel = latestAudioLevel * 0.55f + level * 0.45f
                    if (micMuted) pcmBuf.fill(0, 0, read)
                    val inIdx = try {
                        enc.dequeueInputBuffer(5_000L)
                    } catch (_: Exception) {
                        -1
                    }
                    if (inIdx >= 0) {
                        val inBuf = enc.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val n = minOf(read, inBuf.capacity())
                            inBuf.put(pcmBuf, 0, n)
                            val ptsUs = ((System.nanoTime() - startNs) / 1000L).coerceAtLeast(0L)
                            enc.queueInputBuffer(inIdx, 0, n, ptsUs, 0)
                        }
                    }
                }
            }

            while (running.get()) {
                val outIdx = try {
                    enc.dequeueOutputBuffer(info, 0L)
                } catch (_: Exception) {
                    break
                }
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = enc.outputFormat
                        val asc = fmt.getByteBuffer("csd-0")?.let { byteArrayFromBuffer(it) }
                        if (asc != null) {
                            aacConfigBytes = asc
                            broadcastPacket(Packet.AudioConfig(asc))
                        }
                        synchronized(muxerLock) {
                            if (muxer != null && muxerAudioTrack < 0) {
                                muxerAudioTrack = muxer!!.addTrack(fmt)
                                tryStartMuxer()
                            }
                        }
                    }
                    outIdx >= 0 -> {
                        val buf = enc.getOutputBuffer(outIdx)
                        if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            val bytes = ByteArray(info.size)
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            buf.get(bytes)
                            val tsMs = (info.presentationTimeUs / 1000L).toInt().coerceAtLeast(0)
                            windowBytes.addAndGet(bytes.size.toLong())
                            totalBytes.addAndGet(bytes.size.toLong())
                            broadcastPacket(Packet.AudioFrame(bytes, tsMs))

                            synchronized(muxerLock) {
                                if (muxerStarted && muxerAudioTrack >= 0) {
                                    try {
                                        muxer?.writeSampleData(muxerAudioTrack, ByteBuffer.wrap(bytes), info)
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        }
                        enc.releaseOutputBuffer(outIdx, false)
                    }
                    else -> break
                }
            }
        }
    }

    private fun broadcastPacket(pkt: Packet) {
        synchronized(workerLock) {
            workers.forEach { w ->
                if (!w.queue.offer(pkt)) {
                    // Drop oldest non-config packet so real-time latency stays low
                    if (pkt is Packet.VideoFrame) {
                        w.queue.poll()
                        w.queue.offer(pkt)
                        droppedFrames.incrementAndGet()
                    }
                }
            }
        }
    }

    private fun pumpWorkerLoop(worker: DestWorker) {
        while (running.get() && worker.client.isConnected()) {
            val pkt = worker.queue.poll(300L, TimeUnit.MILLISECONDS) ?: continue
            try {
                when (pkt) {
                    is Packet.VideoConfig -> worker.client.sendAvcSequenceHeader(pkt.sps, pkt.pps)
                    is Packet.VideoFrame -> worker.client.sendVideoNalu(pkt.data, pkt.keyFrame, pkt.tsMs)
                    is Packet.AudioConfig -> worker.client.sendAacSequenceHeader(pkt.asc)
                    is Packet.AudioFrame -> worker.client.sendAacFrame(pkt.data, pkt.tsMs)
                }
            } catch (e: Exception) {
                Log.w(TAG, "[${worker.config.id}] Send error", e)
                updateDestState(
                    worker.config.id,
                    LiveDestinationState(
                        LiveConnectionStatus.ERROR,
                        e.localizedMessage?.take(50) ?: "Disconnected",
                        worker.client.bytesSent.get(),
                    ),
                )
                break
            }
        }
        worker.client.close()
        synchronized(workerLock) { workers.remove(worker) }
    }

    private suspend fun telemetryTickerLoop(backupOnly: Boolean) {
        var lastTickNs = System.nanoTime()
        var lastFrames = 0
        while (running.get()) {
            delay(400L)
            val nowNs = System.nanoTime()
            val dtSec = ((nowNs - lastTickNs) / 1_000_000_000.0).coerceAtLeast(0.1)
            lastTickNs = nowNs

            val bytesDelta = windowBytes.getAndSet(0L)
            val framesNow = encodedFrames.get()
            val fps = ((framesNow - lastFrames) / dtSec).toInt().coerceIn(0, 60)
            lastFrames = framesNow
            val kbps = ((bytesDelta * 8.0) / 1000.0 / dtSec).toInt().coerceAtLeast(0)
            val elapsedMs = (nowNs - startNs) / 1_000_000L

            val destCopy = _telemetry.value.destinationStates.toMutableMap()
            synchronized(workerLock) {
                workers.forEach { w ->
                    if (w.client.isConnected()) {
                        destCopy[w.config.id] = LiveDestinationState(
                            LiveConnectionStatus.LIVE,
                            "LIVE",
                            w.client.bytesSent.get(),
                        )
                    }
                }
            }
            val anyLive = destCopy.values.any { it.status == LiveConnectionStatus.LIVE }
            val anyConnecting = destCopy.values.any { it.status == LiveConnectionStatus.CONNECTING }

            _telemetry.value = LiveTelemetry(
                isStreaming = anyLive || backupOnly,
                isConnecting = anyConnecting && !anyLive,
                elapsedMs = elapsedMs,
                bitrateKbps = kbps,
                currentFps = fps,
                audioLevel = latestAudioLevel,
                droppedFrames = droppedFrames.get(),
                totalBytesSent = totalBytes.get(),
                isRecordingBackup = saveBackup,
                backupFilePath = backupFile?.absolutePath,
                destinationStates = destCopy,
            )
        }
    }

    private fun updateDestState(id: String, state: LiveDestinationState) {
        val next = _telemetry.value.destinationStates.toMutableMap()
        next[id] = state
        _telemetry.value = _telemetry.value.copy(
            destinationStates = next,
            isStreaming = next.values.any { it.status == LiveConnectionStatus.LIVE } ||
                (_telemetry.value.isRecordingBackup && running.get()),
            isConnecting = next.values.any { it.status == LiveConnectionStatus.CONNECTING },
        )
    }

    private fun computeRmsLevel(pcm: ByteArray, length: Int): Float {
        var sumSq = 0.0
        val count = length / 2
        if (count <= 0) return 0f
        var i = 0
        while (i + 1 < length) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort() / 32768.0
            sumSq += sample * sample
            i += 2
        }
        return (sqrt(sumSq / count) * 3.8).toFloat().coerceIn(0f, 1f)
    }

    private fun byteArrayFromBuffer(buf: ByteBuffer): ByteArray {
        val dup = buf.duplicate()
        val arr = ByteArray(dup.remaining())
        dup.get(arr)
        return arr
    }

    /**
     * Converts CameraX YUV_420_888 plane data into a tightly-packed NV12 buffer scaled/rotated
     * to exact encoder dimensions (`targetW` x `targetH`) with optional front-camera mirroring.
     */
    private fun yuv420ToScaledRotatedNv12(
        imageProxy: ImageProxy,
        targetW: Int,
        targetH: Int,
        mirrorX: Boolean,
    ): ByteArray {
        val srcW = imageProxy.width
        val srcH = imageProxy.height
        val rot = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360

        val yPlane = imageProxy.planes[0]
        val uPlane = imageProxy.planes[1]
        val vPlane = imageProxy.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixStride = uPlane.pixelStride

        val ySize = targetW * targetH
        val out = ByteArray(ySize + ySize / 2)

        val effSrcW = if (rot == 90 || rot == 270) srcH else srcW
        val effSrcH = if (rot == 90 || rot == 270) srcW else srcH

        // Center-crop scale to match target aspect ratio cleanly without distortion
        val scale = maxOf(targetW.toFloat() / effSrcW, targetH.toFloat() / effSrcH)
        val cropW = targetW / scale
        val cropH = targetH / scale
        val offX = (effSrcW - cropW) / 2f
        val offY = (effSrcH - cropH) / 2f

        for (dy in 0 until targetH) {
            val ey = (offY + dy / scale).toInt().coerceIn(0, effSrcH - 1)
            val yOutRow = dy * targetW
            val uvOutRow = ySize + (dy / 2) * targetW
            val sampleUvRow = (dy and 1) == 0

            for (dx in 0 until targetW) {
                val mx = if (mirrorX) (targetW - 1 - dx) else dx
                val ex = (offX + mx / scale).toInt().coerceIn(0, effSrcW - 1)

                val (sx, sy) = when (rot) {
                    90 -> ey to (srcH - 1 - ex)
                    180 -> (srcW - 1 - ex) to (srcH - 1 - ey)
                    270 -> (srcW - 1 - ey) to ex
                    else -> ex to ey
                }
                val csx = sx.coerceIn(0, srcW - 1)
                val csy = sy.coerceIn(0, srcH - 1)

                val yIndex = csy * yRowStride + csx * yPixStride
                out[yOutRow + dx] = if (yIndex in 0 until yBuf.limit()) yBuf.get(yIndex) else 16

                if (sampleUvRow && (dx and 1) == 0) {
                    val uvIndex = (csy / 2) * uvRowStride + (csx / 2) * uvPixStride
                    val uVal = if (uvIndex in 0 until uBuf.limit()) uBuf.get(uvIndex) else 128.toByte()
                    val vVal = if (uvIndex in 0 until vBuf.limit()) vBuf.get(uvIndex) else 128.toByte()
                    out[uvOutRow + dx] = uVal
                    out[uvOutRow + dx + 1] = vVal
                }
            }
        }
        return out
    }

    companion object {
        private const val TAG = "LiveBroadcastEngine"
    }
}
