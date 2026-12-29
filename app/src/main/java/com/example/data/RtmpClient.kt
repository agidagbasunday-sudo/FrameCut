package com.example.data

import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.random.Random

/**
 * Pure-Kotlin standards-compliant RTMP / RTMPS (TLS) publisher client.
 * Connects directly to YouTube Live, TikTok Live, Instagram Live, Facebook Live, Twitch,
 * or any custom RTMP/RTMPS ingest endpoint without third-party native dependencies.
 */
class RtmpClient(
    val destinationId: String,
    private val serverUrl: String,
    private val streamKey: String,
) {
    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var output: BufferedOutputStream? = null
    private val writeLock = Any()
    private val connected = AtomicBoolean(false)
    val bytesSent = AtomicLong(0L)

    private var outChunkSize = 4096
    private var inChunkSize = 128
    private var nextTxnId = 1.0
    private var streamId = 1
    private var firstVideoSent = false
    private var firstAudioSent = false
    private var startTimeMs = 0L

    private val prevInHeaders = mutableMapOf<Int, RtmpHeader>()

    private data class RtmpHeader(
        var fmt: Int = 0,
        var timestamp: Int = 0,
        var timestampDelta: Int = 0,
        var messageLength: Int = 0,
        var messageTypeId: Int = 0,
        var messageStreamId: Int = 0,
    )

    private data class ParsedRtmpUrl(
        val isTls: Boolean,
        val host: String,
        val port: Int,
        val app: String,
        val tcUrl: String,
    )

    fun isConnected(): Boolean = connected.get()

    @Throws(IOException::class)
    fun connect(width: Int, height: Int, fps: Int, videoBitrateKbps: Int, audioBitrateKbps: Int) {
        val parsed = parseUrl(serverUrl)
            ?: throw IOException("Invalid RTMP URL. Expected rtmp:// or rtmps:// server address.")
        val cleanKey = streamKey.trim()
        if (cleanKey.isEmpty()) throw IOException("Stream key is empty.")

        val rawSocket = if (parsed.isTls) {
            val s = SSLSocketFactory.getDefault().createSocket() as SSLSocket
            s.connect(InetSocketAddress(parsed.host, parsed.port), CONNECT_TIMEOUT_MS)
            s.soTimeout = READ_TIMEOUT_MS
            s.startHandshake()
            s
        } else {
            Socket().apply {
                connect(InetSocketAddress(parsed.host, parsed.port), CONNECT_TIMEOUT_MS)
                soTimeout = READ_TIMEOUT_MS
            }
        }
        rawSocket.tcpNoDelay = true
        rawSocket.sendBufferSize = 256 * 1024

        socket = rawSocket
        input = DataInputStream(BufferedInputStream(rawSocket.getInputStream(), 32 * 1024))
        output = BufferedOutputStream(rawSocket.getOutputStream(), 64 * 1024)

        performHandshake()
        sendSetChunkSize(outChunkSize)

        // 1. connect
        val connectTxn = nextTxnId++
        sendCommand(
            csid = 3,
            msgStreamId = 0,
            commandName = "connect",
            txnId = connectTxn,
            commandObj = mapOf(
                "app" to parsed.app,
                "type" to "nonprivate",
                "flashVer" to "FMLE/3.0 (compatible; FrameCut/1.0)",
                "tcUrl" to parsed.tcUrl,
                "fpad" to false,
                "capabilities" to 15.0,
                "audioCodecs" to 3575.0,
                "videoCodecs" to 252.0,
                "videoFunction" to 1.0,
            ),
        )
        waitForCommandResult(connectTxn, expectErrorCheck = true)

        // 2. releaseStream + FCPublish (expected by YouTube/Twitch/FMLE ingests)
        sendCommand(3, 0, "releaseStream", nextTxnId++, null, listOf(cleanKey))
        sendCommand(3, 0, "FCPublish", nextTxnId++, null, listOf(cleanKey))

        // 3. createStream
        val createTxn = nextTxnId++
        sendCommand(3, 0, "createStream", createTxn, null)
        val createdStreamId = waitForCreateStreamResult(createTxn)
        streamId = createdStreamId

        // 4. publish
        sendCommand(3, streamId, "publish", 0.0, null, listOf(cleanKey, "live"))
        waitForPublishStart()

        // 5. @setDataFrame / onMetaData
        sendMetadata(width, height, fps, videoBitrateKbps, audioBitrateKbps)

        firstVideoSent = false
        firstAudioSent = false
        startTimeMs = System.currentTimeMillis()
        connected.set(true)
        Log.i(TAG, "[$destinationId] Connected & publishing to ${parsed.host}:${parsed.port}/${parsed.app}")
    }

    fun sendAvcSequenceHeader(sps: ByteArray, pps: ByteArray) {
        if (!connected.get()) return
        val spsClean = stripAnnexBStartCode(sps)
        val ppsClean = stripAnnexBStartCode(pps)
        if (spsClean.size < 4 || ppsClean.isEmpty()) return

        val baos = ByteArrayOutputStream()
        // FLV VideoTagHeader: keyframe (1) + AVC (7)
        baos.write(0x17)
        // AVC packet type: sequence header (0) + composition time 0
        baos.write(0x00)
        baos.write(0x00)
        baos.write(0x00)
        baos.write(0x00)
        // AVCDecoderConfigurationRecord
        baos.write(0x01) // configurationVersion
        baos.write(spsClean[1].toInt() and 0xFF) // AVCProfileIndication
        baos.write(spsClean[2].toInt() and 0xFF) // profile_compatibility
        baos.write(spsClean[3].toInt() and 0xFF) // AVCLevelIndication
        baos.write(0xFF) // lengthSizeMinusOne = 3 (4-byte NAL length)
        baos.write(0xE1) // numOfSequenceParameterSets = 1
        baos.write((spsClean.size ushr 8) and 0xFF)
        baos.write(spsClean.size and 0xFF)
        baos.write(spsClean)
        baos.write(0x01) // numOfPictureParameterSets = 1
        baos.write((ppsClean.size ushr 8) and 0xFF)
        baos.write(ppsClean.size and 0xFF)
        baos.write(ppsClean)

        writeChunkMessage(
            csid = 4,
            timestamp = 0,
            messageTypeId = MSG_VIDEO,
            messageStreamId = streamId,
            payload = baos.toByteArray(),
        )
        firstVideoSent = true
    }

    fun sendVideoNalu(data: ByteArray, isKeyFrame: Boolean, timestampMs: Int) {
        if (!connected.get() || !firstVideoSent) return
        val avcc = annexBToAvcc(data)
        if (avcc.isEmpty()) return

        val payload = ByteArray(5 + avcc.size)
        payload[0] = if (isKeyFrame) 0x17.toByte() else 0x27.toByte()
        payload[1] = 0x01 // AVC NALU
        payload[2] = 0x00 // composition time = 0
        payload[3] = 0x00
        payload[4] = 0x00
        System.arraycopy(avcc, 0, payload, 5, avcc.size)

        writeChunkMessage(
            csid = 4,
            timestamp = timestampMs.coerceAtLeast(0),
            messageTypeId = MSG_VIDEO,
            messageStreamId = streamId,
            payload = payload,
        )
    }

    fun sendAacSequenceHeader(audioSpecificConfig: ByteArray) {
        if (!connected.get() || audioSpecificConfig.isEmpty()) return
        val payload = ByteArray(2 + audioSpecificConfig.size)
        // SoundFormat=AAC(10<<4=0xA0) | Rate=44k(3<<2=0x0C) | Size=16bit(1<<1=0x02) | Stereo(1) => 0xAF
        payload[0] = 0xAF.toByte()
        payload[1] = 0x00 // AAC sequence header
        System.arraycopy(audioSpecificConfig, 0, payload, 2, audioSpecificConfig.size)

        writeChunkMessage(
            csid = 5,
            timestamp = 0,
            messageTypeId = MSG_AUDIO,
            messageStreamId = streamId,
            payload = payload,
        )
        firstAudioSent = true
    }

    fun sendAacFrame(rawAac: ByteArray, timestampMs: Int) {
        if (!connected.get() || !firstAudioSent || rawAac.isEmpty()) return
        val payload = ByteArray(2 + rawAac.size)
        payload[0] = 0xAF.toByte()
        payload[1] = 0x01 // AAC raw
        System.arraycopy(rawAac, 0, payload, 2, rawAac.size)

        writeChunkMessage(
            csid = 5,
            timestamp = timestampMs.coerceAtLeast(0),
            messageTypeId = MSG_AUDIO,
            messageStreamId = streamId,
            payload = payload,
        )
    }

    fun close() {
        val wasConnected = connected.getAndSet(false)
        if (wasConnected) {
            try {
                sendCommand(3, 0, "FCUnpublish", nextTxnId++, null, listOf(streamKey.trim()))
                sendCommand(3, streamId, "deleteStream", nextTxnId++, null, listOf(streamId.toDouble()))
            } catch (_: Exception) {
            }
        }
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        input = null
        output = null
    }

    @Throws(IOException::class)
    private fun performHandshake() {
        val out = output ?: throw IOException("Socket closed")
        val inp = input ?: throw IOException("Socket closed")

        // C0
        out.write(0x03)
        // C1 (1536 bytes: 4-byte time, 4-byte zero, 1528 random)
        val c1 = ByteArray(1536)
        Random.nextBytes(c1)
        for (i in 0..7) c1[i] = 0
        out.write(c1)
        out.flush()

        // S0
        val s0 = inp.readUnsignedByte()
        if (s0 != 0x03) throw IOException("Unsupported RTMP version from server: $s0")

        // S1
        val s1 = ByteArray(1536)
        inp.readFully(s1)

        // C2 echoes S1
        out.write(s1)
        out.flush()

        // S2
        val s2 = ByteArray(1536)
        inp.readFully(s2)
    }

    private fun sendSetChunkSize(chunkSize: Int) {
        val payload = ByteBuffer.allocate(4).putInt(chunkSize).array()
        writeChunkMessage(2, 0, MSG_SET_CHUNK_SIZE, 0, payload)
        outChunkSize = chunkSize
    }

    private fun sendMetadata(width: Int, height: Int, fps: Int, videoBitrateKbps: Int, audioBitrateKbps: Int) {
        val baos = ByteArrayOutputStream()
        writeAmfString(baos, "@setDataFrame")
        writeAmfString(baos, "onMetaData")
        val meta = linkedMapOf<String, Any>(
            "width" to width.toDouble(),
            "height" to height.toDouble(),
            "videodatarate" to videoBitrateKbps.toDouble(),
            "framerate" to fps.toDouble(),
            "videocodecid" to 7.0, // H.264/AVC
            "audiodatarate" to audioBitrateKbps.toDouble(),
            "audiosamplerate" to 44100.0,
            "audiosamplesize" to 16.0,
            "stereo" to true,
            "audiocodecid" to 10.0, // AAC
            "encoder" to "FrameCut Live",
        )
        writeAmfEcmaArray(baos, meta)
        writeChunkMessage(4, 0, MSG_DATA_AMF0, streamId, baos.toByteArray())
    }

    private fun sendCommand(
        csid: Int,
        msgStreamId: Int,
        commandName: String,
        txnId: Double,
        commandObj: Map<String, Any>?,
        extras: List<Any> = emptyList(),
    ) {
        val baos = ByteArrayOutputStream()
        writeAmfString(baos, commandName)
        writeAmfNumber(baos, txnId)
        if (commandObj != null) writeAmfObject(baos, commandObj) else baos.write(0x05) // null
        extras.forEach { writeAmfValue(baos, it) }
        writeChunkMessage(csid, 0, MSG_COMMAND_AMF0, msgStreamId, baos.toByteArray())
    }

    @Throws(IOException::class)
    private fun waitForCommandResult(expectedTxn: Double, expectErrorCheck: Boolean) {
        val deadline = System.currentTimeMillis() + 8000L
        while (System.currentTimeMillis() < deadline) {
            val (hdr, body) = readMessage() ?: continue
            if (hdr.messageTypeId == MSG_SET_CHUNK_SIZE && body.size >= 4) {
                inChunkSize = ByteBuffer.wrap(body).int.coerceIn(1, 65536)
                continue
            }
            if (hdr.messageTypeId == MSG_USER_CONTROL) continue
            if (hdr.messageTypeId == MSG_COMMAND_AMF0 && body.isNotEmpty()) {
                val values = readAmfValues(body)
                val name = values.getOrNull(0) as? String ?: continue
                val txn = (values.getOrNull(1) as? Number)?.toDouble() ?: -1.0
                if (name == "_result" && (txn == expectedTxn || txn == 1.0)) return
                if (expectErrorCheck && name == "_error") {
                    throw IOException("Server rejected RTMP connect (${extractStatusDesc(values)})")
                }
            }
        }
        throw IOException("Timed out waiting for RTMP server handshake response.")
    }

    @Throws(IOException::class)
    private fun waitForCreateStreamResult(expectedTxn: Double): Int {
        val deadline = System.currentTimeMillis() + 8000L
        while (System.currentTimeMillis() < deadline) {
            val (hdr, body) = readMessage() ?: continue
            if (hdr.messageTypeId == MSG_SET_CHUNK_SIZE && body.size >= 4) {
                inChunkSize = ByteBuffer.wrap(body).int.coerceIn(1, 65536)
                continue
            }
            if (hdr.messageTypeId == MSG_COMMAND_AMF0 && body.isNotEmpty()) {
                val values = readAmfValues(body)
                val name = values.getOrNull(0) as? String ?: continue
                val txn = (values.getOrNull(1) as? Number)?.toDouble() ?: -1.0
                if (name == "_result" && txn == expectedTxn) {
                    val id = (values.getOrNull(3) as? Number)?.toInt() ?: 1
                    return id.coerceAtLeast(1)
                }
                if (name == "_error") {
                    throw IOException("Unable to create RTMP stream (${extractStatusDesc(values)})")
                }
            }
        }
        throw IOException("Timed out waiting for createStream response.")
    }

    @Throws(IOException::class)
    private fun waitForPublishStart() {
        val deadline = System.currentTimeMillis() + 9000L
        while (System.currentTimeMillis() < deadline) {
            val (hdr, body) = readMessage() ?: continue
            if (hdr.messageTypeId == MSG_SET_CHUNK_SIZE && body.size >= 4) {
                inChunkSize = ByteBuffer.wrap(body).int.coerceIn(1, 65536)
                continue
            }
            if (hdr.messageTypeId == MSG_COMMAND_AMF0 && body.isNotEmpty()) {
                val values = readAmfValues(body)
                val name = values.getOrNull(0) as? String ?: continue
                if (name == "onStatus") {
                    val info = values.getOrNull(3) as? Map<*, *>
                    val code = info?.get("code")?.toString().orEmpty()
                    val level = info?.get("level")?.toString().orEmpty()
                    if (code.contains("Publish.Start", ignoreCase = true)) return
                    if (level.equals("error", ignoreCase = true) || code.contains("Failed", ignoreCase = true)) {
                        val desc = info?.get("description")?.toString().orEmpty()
                        throw IOException("Stream rejected: $desc ($code)")
                    }
                }
                if (name == "_error") {
                    throw IOException("Publish error (${extractStatusDesc(values)})")
                }
            }
        }
        throw IOException("Timed out waiting for platform to accept stream key.")
    }

    private fun extractStatusDesc(values: List<Any?>): String {
        val info = values.getOrNull(3) as? Map<*, *> ?: return "rejected"
        return info["description"]?.toString() ?: info["code"]?.toString() ?: "rejected"
    }

    private fun writeChunkMessage(
        csid: Int,
        timestamp: Int,
        messageTypeId: Int,
        messageStreamId: Int,
        payload: ByteArray,
    ) {
        synchronized(writeLock) {
            val out = output ?: return
            try {
                // fmt = 0 (full 11-byte message header)
                writeBasicHeader(out, 0, csid)
                val tsField = if (timestamp >= 0xFFFFFF) 0xFFFFFF else timestamp.coerceAtLeast(0)
                out.write((tsField ushr 16) and 0xFF)
                out.write((tsField ushr 8) and 0xFF)
                out.write(tsField and 0xFF)
                // message length (3 bytes big-endian)
                out.write((payload.size ushr 16) and 0xFF)
                out.write((payload.size ushr 8) and 0xFF)
                out.write(payload.size and 0xFF)
                out.write(messageTypeId and 0xFF)
                // message stream id (4 bytes little-endian)
                out.write(messageStreamId and 0xFF)
                out.write((messageStreamId ushr 8) and 0xFF)
                out.write((messageStreamId ushr 16) and 0xFF)
                out.write((messageStreamId ushr 24) and 0xFF)
                if (tsField == 0xFFFFFF) {
                    out.write((timestamp ushr 24) and 0xFF)
                    out.write((timestamp ushr 16) and 0xFF)
                    out.write((timestamp ushr 8) and 0xFF)
                    out.write(timestamp and 0xFF)
                }

                var offset = 0
                while (offset < payload.size) {
                    val toWrite = minOf(outChunkSize, payload.size - offset)
                    if (offset > 0) {
                        writeBasicHeader(out, 3, csid) // continuation chunk
                    }
                    out.write(payload, offset, toWrite)
                    offset += toWrite
                }
                out.flush()
                bytesSent.addAndGet(payload.size.toLong())
            } catch (e: IOException) {
                connected.set(false)
                throw e
            }
        }
    }

    private fun writeBasicHeader(out: OutputStream, fmt: Int, csid: Int) {
        val f = (fmt and 0x03) shl 6
        if (csid in 2..63) {
            out.write(f or csid)
        } else if (csid in 64..319) {
            out.write(f)
            out.write(csid - 64)
        } else {
            out.write(f or 1)
            val adj = csid - 64
            out.write(adj and 0xFF)
            out.write((adj ushr 8) and 0xFF)
        }
    }

    private fun readMessage(): Pair<RtmpHeader, ByteArray>? {
        val inp = input ?: throw IOException("Socket closed")
        val baos = ByteArrayOutputStream()
        var currentHeader: RtmpHeader? = null
        while (true) {
            val firstByte = inp.readUnsignedByte()
            val fmt = (firstByte ushr 6) and 0x03
            var csid = firstByte and 0x3F
            if (csid == 0) {
                csid = inp.readUnsignedByte() + 64
            } else if (csid == 1) {
                csid = inp.readUnsignedByte() + (inp.readUnsignedByte() shl 8) + 64
            }
            val prev = prevInHeaders.getOrPut(csid) { RtmpHeader() }
            val hdr = prev.copy(fmt = fmt)
            when (fmt) {
                0 -> {
                    val ts = readUInt24(inp)
                    hdr.messageLength = readUInt24(inp)
                    hdr.messageTypeId = inp.readUnsignedByte()
                    hdr.messageStreamId = readInt32LE(inp)
                    hdr.timestamp = if (ts == 0xFFFFFF) inp.readInt() else ts
                }
                1 -> {
                    val delta = readUInt24(inp)
                    hdr.messageLength = readUInt24(inp)
                    hdr.messageTypeId = inp.readUnsignedByte()
                    hdr.timestampDelta = if (delta == 0xFFFFFF) inp.readInt() else delta
                    hdr.timestamp += hdr.timestampDelta
                }
                2 -> {
                    val delta = readUInt24(inp)
                    hdr.timestampDelta = if (delta == 0xFFFFFF) inp.readInt() else delta
                    hdr.timestamp += hdr.timestampDelta
                }
                3 -> Unit
            }
            prevInHeaders[csid] = hdr
            currentHeader = hdr
            val remaining = hdr.messageLength - baos.size()
            if (remaining <= 0) break
            val chunkLen = minOf(inChunkSize, remaining)
            val buf = ByteArray(chunkLen)
            inp.readFully(buf)
            baos.write(buf)
            if (baos.size() >= hdr.messageLength) break
        }
        val finalHdr = currentHeader ?: return null
        return finalHdr to baos.toByteArray()
    }

    private fun readUInt24(inp: DataInputStream): Int {
        val b0 = inp.readUnsignedByte()
        val b1 = inp.readUnsignedByte()
        val b2 = inp.readUnsignedByte()
        return (b0 shl 16) or (b1 shl 8) or b2
    }

    private fun readInt32LE(inp: DataInputStream): Int {
        val b0 = inp.readUnsignedByte()
        val b1 = inp.readUnsignedByte()
        val b2 = inp.readUnsignedByte()
        val b3 = inp.readUnsignedByte()
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }

    // --- AMF0 Codec ---
    private fun writeAmfValue(out: OutputStream, value: Any?) {
        when (value) {
            null -> out.write(0x05)
            is Boolean -> {
                out.write(0x01)
                out.write(if (value) 1 else 0)
            }
            is Number -> writeAmfNumber(out, value.toDouble())
            is String -> writeAmfString(out, value)
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                writeAmfObject(out, value as Map<String, Any>)
            }
            else -> writeAmfString(out, value.toString())
        }
    }

    private fun writeAmfNumber(out: OutputStream, v: Double) {
        out.write(0x00)
        out.write(ByteBuffer.allocate(8).putDouble(v).array())
    }

    private fun writeAmfString(out: OutputStream, s: String) {
        val bytes = s.toByteArray(Charsets.UTF_8)
        out.write(0x02)
        out.write((bytes.size ushr 8) and 0xFF)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
    }

    private fun writeAmfObject(out: OutputStream, map: Map<String, Any>) {
        out.write(0x03)
        map.forEach { (k, v) ->
            val kb = k.toByteArray(Charsets.UTF_8)
            out.write((kb.size ushr 8) and 0xFF)
            out.write(kb.size and 0xFF)
            out.write(kb)
            writeAmfValue(out, v)
        }
        out.write(0x00)
        out.write(0x00)
        out.write(0x09) // object end
    }

    private fun writeAmfEcmaArray(out: OutputStream, map: Map<String, Any>) {
        out.write(0x08)
        out.write(ByteBuffer.allocate(4).putInt(map.size).array())
        map.forEach { (k, v) ->
            val kb = k.toByteArray(Charsets.UTF_8)
            out.write((kb.size ushr 8) and 0xFF)
            out.write(kb.size and 0xFF)
            out.write(kb)
            writeAmfValue(out, v)
        }
        out.write(0x00)
        out.write(0x00)
        out.write(0x09)
    }

    private fun readAmfValues(data: ByteArray): List<Any?> {
        val result = mutableListOf<Any?>()
        val buf = ByteBuffer.wrap(data)
        while (buf.hasRemaining()) {
            try {
                result.add(readAmfOne(buf))
            } catch (_: Exception) {
                break
            }
        }
        return result
    }

    private fun readAmfOne(buf: ByteBuffer): Any? {
        if (!buf.hasRemaining()) return null
        return when (buf.get().toInt() and 0xFF) {
            0x00 -> if (buf.remaining() >= 8) buf.double else 0.0
            0x01 -> if (buf.hasRemaining()) buf.get().toInt() != 0 else false
            0x02 -> readAmfStr(buf)
            0x03 -> readAmfObj(buf)
            0x05, 0x06 -> null
            0x08 -> {
                if (buf.remaining() >= 4) buf.int // count
                readAmfObj(buf)
            }
            else -> null
        }
    }

    private fun readAmfStr(buf: ByteBuffer): String {
        if (buf.remaining() < 2) return ""
        val len = buf.short.toInt() and 0xFFFF
        if (buf.remaining() < len) return ""
        val bytes = ByteArray(len)
        buf.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private fun readAmfObj(buf: ByteBuffer): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        while (buf.remaining() >= 3) {
            val len = buf.short.toInt() and 0xFFFF
            if (len == 0) {
                val endMarker = buf.get().toInt() and 0xFF
                if (endMarker == 0x09) break
            }
            if (buf.remaining() < len) break
            val kb = ByteArray(len)
            buf.get(kb)
            val key = String(kb, Charsets.UTF_8)
            map[key] = readAmfOne(buf)
        }
        return map
    }

    private fun stripAnnexBStartCode(data: ByteArray): ByteArray {
        if (data.size >= 4 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
            data[2] == 0.toByte() && data[3] == 1.toByte()
        ) return data.copyOfRange(4, data.size)
        if (data.size >= 3 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
            data[2] == 1.toByte()
        ) return data.copyOfRange(3, data.size)
        return data
    }

    private fun annexBToAvcc(data: ByteArray): ByteArray {
        val nalus = mutableListOf<ByteArray>()
        var i = 0
        var start = -1
        while (i < data.size) {
            val is4 = i + 3 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()
            val is3 = !is4 && i + 2 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                data[i + 2] == 1.toByte()
            if (is4 || is3) {
                if (start >= 0 && i > start) {
                    val nal = data.copyOfRange(start, i)
                    val nalType = nal[0].toInt() and 0x1F
                    if (nalType != 7 && nalType != 8 && nalType != 9) { // exclude SPS/PPS/AUD duplicates
                        nalus.add(nal)
                    }
                }
                i += if (is4) 4 else 3
                start = i
            } else {
                i++
            }
        }
        if (start >= 0 && start < data.size) {
            val nal = data.copyOfRange(start, data.size)
            val nalType = nal[0].toInt() and 0x1F
            if (nalType != 7 && nalType != 8 && nalType != 9) nalus.add(nal)
        }
        if (nalus.isEmpty()) {
            // Input might already be a raw single NAL without start code
            val cleaned = stripAnnexBStartCode(data)
            if (cleaned.isEmpty()) return ByteArray(0)
            nalus.add(cleaned)
        }

        val out = ByteArrayOutputStream(data.size + nalus.size * 4)
        nalus.forEach { nal ->
            val len = nal.size
            out.write((len ushr 24) and 0xFF)
            out.write((len ushr 16) and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(nal)
        }
        return out.toByteArray()
    }

    private fun parseUrl(url: String): ParsedRtmpUrl? {
        val trimmed = url.trim().trimEnd('/')
        val isTls = when {
            trimmed.startsWith("rtmps://", ignoreCase = true) -> true
            trimmed.startsWith("rtmp://", ignoreCase = true) -> false
            else -> return null
        }
        val schemeLen = if (isTls) 8 else 7
        val rest = trimmed.substring(schemeLen)
        val slashIdx = rest.indexOf('/')
        if (slashIdx <= 0) return null
        val hostPort = rest.substring(0, slashIdx)
        val app = rest.substring(slashIdx + 1).trimEnd('/')
        if (app.isEmpty()) return null
        val colonIdx = hostPort.indexOf(':')
        val host = if (colonIdx > 0) hostPort.substring(0, colonIdx) else hostPort
        val port = if (colonIdx > 0) {
            hostPort.substring(colonIdx + 1).toIntOrNull() ?: if (isTls) 443 else 1935
        } else {
            if (isTls) 443 else 1935
        }
        val scheme = if (isTls) "rtmps" else "rtmp"
        val tcUrl = "$scheme://$hostPort/$app"
        return ParsedRtmpUrl(isTls = isTls, host = host, port = port, app = app, tcUrl = tcUrl)
    }

    companion object {
        private const val TAG = "RtmpClient"
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val READ_TIMEOUT_MS = 10000
        private const val MSG_SET_CHUNK_SIZE = 1
        private const val MSG_USER_CONTROL = 4
        private const val MSG_AUDIO = 8
        private const val MSG_VIDEO = 9
        private const val MSG_DATA_AMF0 = 18
        private const val MSG_COMMAND_AMF0 = 20
    }
}
