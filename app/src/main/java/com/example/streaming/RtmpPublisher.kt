package com.example.streaming

import android.net.Uri
import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocketFactory

/**
 * Lightweight pure-Kotlin RTMP/RTMPS FLV publisher for YouTube Live ingest.
 * Performs standard RTMP handshake, AMF0 connect/createStream/publish,
 * and sends H.264 (AVC) and AAC-LC packets.
 */
class RtmpPublisher {

    companion object {
        private const val TAG = "RtmpPublisher"
        private const val RTMP_VERSION: Byte = 3
        private const val HANDSHAKE_SIZE = 1536
        private const val DEFAULT_CHUNK_SIZE = 4096
        private const val MSG_SET_CHUNK_SIZE = 1
        private const val MSG_AUDIO = 8
        private const val MSG_VIDEO = 9
        private const val MSG_COMMAND_AMF0 = 20
        private const val CSID_PROTOCOL = 2
        private const val CSID_COMMAND = 3
        private const val CSID_AUDIO = 4
        private const val CSID_VIDEO = 6
    }

    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var output: BufferedOutputStream? = null
    private val sendLock = Any()
    private val connected = AtomicBoolean(false)
    private var streamId = 1
    private var peerChunkSize = 128
    @Volatile private var avcHeaderSent = false
    @Volatile private var aacHeaderSent = false

    val isConnected: Boolean
        get() = connected.get()

    val hasAvcHeader: Boolean
        get() = avcHeaderSent

    fun connect(ingestionAddress: String, streamKey: String): Result<Unit> = runCatching {
        disconnect()
        val parsed = Uri.parse(ingestionAddress)
        val scheme = parsed.scheme?.lowercase() ?: "rtmp"
        val isSecure = scheme == "rtmps"
        val host = parsed.host ?: error("Invalid RTMP host in $ingestionAddress")
        val port = if (parsed.port > 0) parsed.port else if (isSecure) 443 else 1935
        val app = parsed.path?.trim('/')?.ifBlank { "live2" } ?: "live2"
        val tcUrl = "$scheme://$host:$port/$app"

        val sock = if (isSecure) {
            SSLSocketFactory.getDefault().createSocket()
        } else {
            Socket()
        }
        sock.tcpNoDelay = true
        sock.soTimeout = 12_000
        sock.connect(InetSocketAddress(host, port), 10_000)

        socket = sock
        input = DataInputStream(BufferedInputStream(sock.getInputStream()))
        output = BufferedOutputStream(sock.getOutputStream())

        performHandshake(input!!, output!!)
        sendSetChunkSize(output!!, DEFAULT_CHUNK_SIZE)
        sendConnectCommand(output!!, app, tcUrl)
        readUntilResult(input!!, expectedTxn = 1.0)
        sendCreateStreamCommand(output!!)
        readUntilResult(input!!, expectedTxn = 2.0)
        sendPublishCommand(output!!, streamKey)
        // Allow server to acknowledge onStatus NetStream.Publish.Start
        runCatching { sock.soTimeout = 3000; drainInitialStatus(input!!) }
        sock.soTimeout = 8000

        avcHeaderSent = false
        aacHeaderSent = false
        connected.set(true)
        Log.i(TAG, "RTMP connected to $tcUrl")
        Unit
    }.onFailure {
        Log.e(TAG, "RTMP connect failed: ${it.message}")
        disconnect()
    }

    fun disconnect() {
        connected.set(false)
        avcHeaderSent = false
        aacHeaderSent = false
        peerChunkSize = 128
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    fun sendAvcSequenceHeader(sps: ByteArray, pps: ByteArray, timestampMs: Int) {
        if (!connected.get()) return
        val out = ByteArrayOutputStream()
        // FLV VideoTagHeader: keyframe (1) + AVC (7)
        out.write(0x17)
        // AVCPacketType = 0 (sequence header), CompositionTime = 0
        out.write(byteArrayOf(0x00, 0x00, 0x00, 0x00))
        // AVCDecoderConfigurationRecord
        out.write(0x01)
        out.write(sps.getOrElse(1) { 0x42 }.toInt())
        out.write(sps.getOrElse(2) { 0x00 }.toInt())
        out.write(sps.getOrElse(3) { 0x1F }.toInt())
        out.write(0xFF) // lengthSizeMinusOne = 3 (4-byte NAL length)
        out.write(0xE1) // numOfSPS = 1
        out.write((sps.size shr 8) and 0xFF)
        out.write(sps.size and 0xFF)
        out.write(sps)
        out.write(0x01) // numOfPPS = 1
        out.write((pps.size shr 8) and 0xFF)
        out.write(pps.size and 0xFF)
        out.write(pps)

        synchronized(sendLock) {
            writePacketLocked(CSID_VIDEO, MSG_VIDEO, streamId, timestampMs, out.toByteArray())
            avcHeaderSent = true
        }
    }

    fun sendAvcFrame(annexBNalu: ByteArray, isKeyFrame: Boolean, timestampMs: Int): Int {
        if (!connected.get() || !avcHeaderSent) return 0
        val nalData = stripStartCode(annexBNalu)
        if (nalData.isEmpty()) return 0
        val out = ByteArrayOutputStream(nalData.size + 12)
        out.write(if (isKeyFrame) 0x17 else 0x27)
        out.write(byteArrayOf(0x01, 0x00, 0x00, 0x00)) // AVCPacketType = 1 (NALU)
        out.write((nalData.size shr 24) and 0xFF)
        out.write((nalData.size shr 16) and 0xFF)
        out.write((nalData.size shr 8) and 0xFF)
        out.write(nalData.size and 0xFF)
        out.write(nalData)
        val payload = out.toByteArray()
        synchronized(sendLock) {
            writePacketLocked(CSID_VIDEO, MSG_VIDEO, streamId, timestampMs, payload)
        }
        return payload.size
    }

    fun sendAacSequenceHeader(sampleRateHz: Int = 44100, channels: Int = 2, timestampMs: Int = 0) {
        if (!connected.get()) return
        val srIdx = when (sampleRateHz) {
            48000 -> 3
            44100 -> 4
            else -> 4
        }
        val audioObjectType = 2 // AAC-LC
        val b0 = ((audioObjectType shl 3) or (srIdx shr 1)) and 0xFF
        val b1 = (((srIdx and 1) shl 7) or (channels shl 3)) and 0xFF
        val payload = byteArrayOf(0xAF.toByte(), 0x00, b0.toByte(), b1.toByte())
        synchronized(sendLock) {
            writePacketLocked(CSID_AUDIO, MSG_AUDIO, streamId, timestampMs, payload)
            aacHeaderSent = true
        }
    }

    fun sendAacFrame(rawAac: ByteArray, timestampMs: Int): Int {
        if (!connected.get() || !aacHeaderSent || rawAac.isEmpty()) return 0
        val payload = ByteArray(rawAac.size + 2)
        payload[0] = 0xAF.toByte() // AAC, 44kHz, 16-bit, stereo
        payload[1] = 0x01 // raw AAC frame data
        System.arraycopy(rawAac, 0, payload, 2, rawAac.size)
        synchronized(sendLock) {
            writePacketLocked(CSID_AUDIO, MSG_AUDIO, streamId, timestampMs, payload)
        }
        return payload.size
    }

    private fun performHandshake(inStream: DataInputStream, outStream: OutputStream) {
        val random = SecureRandom()
        val c1 = ByteArray(HANDSHAKE_SIZE)
        random.nextBytes(c1)
        // Timestamp = 0, Zero = 0
        for (i in 0 until 8) c1[i] = 0

        outStream.write(byteArrayOf(RTMP_VERSION))
        outStream.write(c1)
        outStream.flush()

        val s0 = inStream.readByte()
        require(s0 == RTMP_VERSION) { "Unsupported RTMP server version: $s0" }
        val s1 = ByteArray(HANDSHAKE_SIZE)
        inStream.readFully(s1)
        val s2 = ByteArray(HANDSHAKE_SIZE)
        inStream.readFully(s2)

        // Echo S1 as C2
        outStream.write(s1)
        outStream.flush()
    }

    private fun sendSetChunkSize(outStream: OutputStream, chunkSize: Int) {
        val data = ByteBuffer.allocate(4).putInt(chunkSize).array()
        writePacketLocked(CSID_PROTOCOL, MSG_SET_CHUNK_SIZE, 0, 0, data)
    }

    private fun sendConnectCommand(outStream: OutputStream, app: String, tcUrl: String) {
        val amf = ByteArrayOutputStream()
        writeAmfString(amf, "connect")
        writeAmfNumber(amf, 1.0)
        amf.write(0x03) // Object start
        writeAmfProperty(amf, "app", app)
        writeAmfProperty(amf, "flashVer", "FMLE/3.0 (compatible; SKLiveStudio/1.0)")
        writeAmfProperty(amf, "tcUrl", tcUrl)
        writeAmfPropertyBool(amf, "fpad", false)
        writeAmfPropertyNum(amf, "capabilities", 15.0)
        writeAmfPropertyNum(amf, "audioCodecs", 0x0400.toDouble()) // AAC
        writeAmfPropertyNum(amf, "videoCodecs", 0x0080.toDouble()) // H.264
        writeAmfPropertyNum(amf, "videoFunction", 1.0)
        amf.write(byteArrayOf(0x00, 0x00, 0x09)) // Object end
        writePacketLocked(CSID_COMMAND, MSG_COMMAND_AMF0, 0, 0, amf.toByteArray())
    }

    private fun sendCreateStreamCommand(outStream: OutputStream) {
        val amf = ByteArrayOutputStream()
        writeAmfString(amf, "createStream")
        writeAmfNumber(amf, 2.0)
        amf.write(0x05) // NULL
        writePacketLocked(CSID_COMMAND, MSG_COMMAND_AMF0, 0, 0, amf.toByteArray())
    }

    private fun sendPublishCommand(outStream: OutputStream, streamKey: String) {
        val amf = ByteArrayOutputStream()
        writeAmfString(amf, "publish")
        writeAmfNumber(amf, 0.0)
        amf.write(0x05) // NULL
        writeAmfString(amf, streamKey)
        writeAmfString(amf, "live")
        writePacketLocked(CSID_COMMAND, MSG_COMMAND_AMF0, streamId, 0, amf.toByteArray())
    }

    private fun writePacketLocked(
        csid: Int,
        msgTypeId: Int,
        msgStreamId: Int,
        timestampMs: Int,
        payload: ByteArray
    ) {
        val out = output ?: return
        try {
            val len = payload.size
            // Format 0 header (12 bytes)
            out.write(csid and 0x3F)
            val ts = timestampMs.coerceAtLeast(0)
            val extTs = ts >= 0xFFFFFF
            val headerTs = if (extTs) 0xFFFFFF else ts
            out.write((headerTs shr 16) and 0xFF)
            out.write((headerTs shr 8) and 0xFF)
            out.write(headerTs and 0xFF)
            out.write((len shr 16) and 0xFF)
            out.write((len shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(msgTypeId and 0xFF)
            // Message stream ID little-endian
            out.write(msgStreamId and 0xFF)
            out.write((msgStreamId shr 8) and 0xFF)
            out.write((msgStreamId shr 16) and 0xFF)
            out.write((msgStreamId shr 24) and 0xFF)
            if (extTs) {
                out.write((ts shr 24) and 0xFF)
                out.write((ts shr 16) and 0xFF)
                out.write((ts shr 8) and 0xFF)
                out.write(ts and 0xFF)
            }

            var offset = 0
            while (offset < len) {
                val chunk = minOf(DEFAULT_CHUNK_SIZE, len - offset)
                if (offset > 0) {
                    // Format 3 continuation header
                    out.write(0xC0 or (csid and 0x3F))
                    if (extTs) {
                        out.write((ts shr 24) and 0xFF)
                        out.write((ts shr 16) and 0xFF)
                        out.write((ts shr 8) and 0xFF)
                        out.write(ts and 0xFF)
                    }
                }
                out.write(payload, offset, chunk)
                offset += chunk
            }
            out.flush()
        } catch (e: Exception) {
            Log.e(TAG, "RTMP write error: ${e.message}")
            connected.set(false)
        }
    }

    private fun readUntilResult(inStream: DataInputStream, expectedTxn: Double) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 8000L) {
            val available = runCatching { inStream.readUnsignedByte() }.getOrElse { break }
            val fmt = (available shr 6) and 0x03
            val msgLen = when (fmt) {
                0 -> {
                    inStream.skipBytes(3)
                    val b0 = inStream.readUnsignedByte()
                    val b1 = inStream.readUnsignedByte()
                    val b2 = inStream.readUnsignedByte()
                    val msgType = inStream.readUnsignedByte()
                    inStream.skipBytes(4)
                    val len = (b0 shl 16) or (b1 shl 8) or b2
                    if (msgType == MSG_SET_CHUNK_SIZE && len == 4) {
                        peerChunkSize = inStream.readInt().coerceIn(128, 65536)
                        continue
                    }
                    if (msgType == MSG_COMMAND_AMF0) {
                        val toRead = len.coerceAtMost(peerChunkSize).coerceAtMost(4096)
                        val data = ByteArray(toRead)
                        inStream.readFully(data)
                        if (len > toRead) {
                            inStream.skipBytes((len - toRead).coerceAtMost(8192))
                        }
                        val text = String(data, Charsets.ISO_8859_1)
                        if (text.contains("_result")) return
                        if (text.contains("_error")) error("RTMP server rejected command (txn $expectedTxn).")
                        continue
                    }
                    len
                }
                1 -> {
                    inStream.skipBytes(3)
                    val b0 = inStream.readUnsignedByte()
                    val b1 = inStream.readUnsignedByte()
                    val b2 = inStream.readUnsignedByte()
                    inStream.skipBytes(1)
                    (b0 shl 16) or (b1 shl 8) or b2
                }
                2 -> {
                    inStream.skipBytes(3)
                    0
                }
                else -> 0
            }
            if (msgLen > 0) inStream.skipBytes(msgLen.coerceAtMost(8192))
        }
    }

    private fun drainInitialStatus(inStream: DataInputStream) {
        if (inStream.available() > 0) {
            val buf = ByteArray(inStream.available().coerceAtMost(4096))
            inStream.read(buf)
        }
    }

    private fun stripStartCode(data: ByteArray): ByteArray {
        return when {
            data.size > 4 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
                data[2] == 0.toByte() && data[3] == 1.toByte() -> data.copyOfRange(4, data.size)
            data.size > 3 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
                data[2] == 1.toByte() -> data.copyOfRange(3, data.size)
            else -> data
        }
    }

    private fun writeAmfString(out: ByteArrayOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        out.write(0x02)
        out.write((bytes.size shr 8) and 0xFF)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
    }

    private fun writeAmfNumber(out: ByteArrayOutputStream, value: Double) {
        out.write(0x00)
        out.write(ByteBuffer.allocate(8).putDouble(value).array())
    }

    private fun writeAmfProperty(out: ByteArrayOutputStream, key: String, value: String) {
        val k = key.toByteArray(Charsets.UTF_8)
        out.write((k.size shr 8) and 0xFF)
        out.write(k.size and 0xFF)
        out.write(k)
        writeAmfString(out, value)
    }

    private fun writeAmfPropertyBool(out: ByteArrayOutputStream, key: String, value: Boolean) {
        val k = key.toByteArray(Charsets.UTF_8)
        out.write((k.size shr 8) and 0xFF)
        out.write(k.size and 0xFF)
        out.write(k)
        out.write(0x01)
        out.write(if (value) 1 else 0)
    }

    private fun writeAmfPropertyNum(out: ByteArrayOutputStream, key: String, value: Double) {
        val k = key.toByteArray(Charsets.UTF_8)
        out.write((k.size shr 8) and 0xFF)
        out.write(k.size and 0xFF)
        out.write(k)
        writeAmfNumber(out, value)
    }
}
