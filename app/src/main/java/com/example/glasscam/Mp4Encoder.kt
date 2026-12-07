package com.example.glasscam

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.FileDescriptor

/**
 * Mã hoá các khung ảnh (Bitmap) thành video H.264 trong file MP4.
 * Dùng COLOR_FormatYUV420Flexible + getInputImage để không phụ thuộc layout YUV của máy.
 */
class Mp4Encoder(width: Int, height: Int, fd: FileDescriptor) {

    companion object { private const val TAG = "Mp4Encoder" }

    private val w = width and 1.inv()
    private val h = height and 1.inv()
    private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    private val muxer = MediaMuxer(fd, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var muxerStarted = false
    private var startUs = -1L
    private var frames = 0
    private val yuv = ByteArray(w * h * 3 / 2)

    init {
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, (w * h * 4).coerceIn(1_500_000, 6_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, 15)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }

    fun size() = Pair(w, h)

    fun encode(bitmap: Bitmap) {
        val bmp = if (bitmap.width == w && bitmap.height == h) bitmap
        else Bitmap.createScaledBitmap(bitmap, w, h, true)
        if (startUs < 0) startUs = System.nanoTime() / 1000
        val pts = System.nanoTime() / 1000 - startUs

        val idx = codec.dequeueInputBuffer(10_000)
        if (idx >= 0) {
            val image = codec.getInputImage(idx)
            if (image != null) {
                fillYuv(bmp, image)
                codec.queueInputBuffer(idx, 0, w * h * 3 / 2, pts, 0)
                frames++
            } else {
                codec.queueInputBuffer(idx, 0, 0, pts, 0)
            }
        }
        drain(false)
    }

    private fun fillYuv(bmp: Bitmap, image: android.media.Image) {
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val yP = image.planes[0]; val uP = image.planes[1]; val vP = image.planes[2]
        val yB = yP.buffer; val uB = uP.buffer; val vB = vP.buffer
        val yRow = yP.rowStride; val uRow = uP.rowStride; val vRow = vP.rowStride
        val uPix = uP.pixelStride; val vPix = vP.pixelStride

        var i = 0
        for (y in 0 until h) {
            var yo = y * yRow
            for (x in 0 until w) {
                val c = px[i++]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                val Y = (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
                yB.put(yo + x, Y.toByte())
            }
        }
        for (cy in 0 until h / 2) {
            for (cx in 0 until w / 2) {
                val c = px[(cy * 2) * w + (cx * 2)]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                val U = (-0.169 * r - 0.331 * g + 0.5 * b + 128).toInt().coerceIn(0, 255)
                val V = (0.5 * r - 0.419 * g - 0.081 * b + 128).toInt().coerceIn(0, 255)
                uB.put(cy * uRow + cx * uPix, U.toByte())
                vB.put(cy * vRow + cx * vPix, V.toByte())
            }
        }
    }

    private fun drain(end: Boolean) {
        while (true) {
            val oi = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
            when {
                oi == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return else continue
                oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = muxer.addTrack(codec.outputFormat); muxer.start(); muxerStarted = true
                }
                oi >= 0 -> {
                    val buf = codec.getOutputBuffer(oi)
                    val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (buf != null && !isConfig && info.size > 0 && muxerStarted) {
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        muxer.writeSampleData(track, buf, info)
                    }
                    codec.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    /** @return true nếu đã ghi được khung hình hợp lệ. */
    fun stop(): Boolean {
        var ok = false
        try {
            val idx = codec.dequeueInputBuffer(100_000)
            if (idx >= 0) codec.queueInputBuffer(idx, 0, 0,
                (System.nanoTime() / 1000 - (if (startUs < 0) 0 else startUs)),
                MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
            ok = muxerStarted && frames > 0
        } catch (e: Exception) { Log.e(TAG, "stop", e) }
        try { codec.stop() } catch (_: Exception) {}
        codec.release()
        try { if (muxerStarted) muxer.stop() } catch (_: Exception) {}
        try { muxer.release() } catch (_: Exception) {}
        return ok
    }
}
