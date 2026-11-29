package com.example.screenrecorder

import android.annotation.SuppressLint
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Bundle
import android.util.Log
import android.view.Surface
import java.io.FileDescriptor
import java.nio.ByteOrder

enum class AudioMode(val usesMic: Boolean, val usesInternal: Boolean) {
    NONE(false, false),
    MIC(true, false),
    INTERNAL(false, true),
    BOTH(true, true),
}

/**
 * Ghi màn hình (H.264) + âm thanh (AAC) vào MP4.
 * Âm thanh trong máy dùng AudioPlaybackCapture (Android 10+), có thể trộn cùng micro.
 */
class ScreenRecorder(
    private val projection: MediaProjection,
    width: Int,
    height: Int,
    private val dpi: Int,
    private val audioMode: AudioMode,
    output: FileDescriptor,
) {
    companion object {
        private const val TAG = "ScreenRecorder"
        private const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val AUDIO_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
        private const val FPS = 30
        private const val SAMPLE_RATE = 44100
        private const val CHANNELS = 2
        private const val FRAME_SAMPLES = 1024 // mẫu mỗi kênh trong 1 lần đọc
    }

    private val muxer = MediaMuxer(output, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val muxLock = Object()
    private val expectedTracks = if (audioMode == AudioMode.NONE) 1 else 2
    private var addedTracks = 0
    private var muxerStarted = false
    private var samplesWritten = 0

    private var videoTrack = -1
    private var audioTrack = -1

    private val videoW: Int
    private val videoH: Int
    private lateinit var videoCodec: MediaCodec
    private var inputSurface: Surface? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoThread: Thread? = null

    private var audioCodec: MediaCodec? = null
    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null
    private var audioThread: Thread? = null

    @Volatile private var running = false

    init {
        val size = pickVideoSize(width, height)
        videoW = size.first
        videoH = size.second
    }

    fun start() {
        setupVideo()
        if (audioMode != AudioMode.NONE) setupAudio()
        running = true

        videoThread = Thread({ drainVideo() }, "video-enc").also { it.start() }
        if (audioCodec != null) {
            micRecord?.startRecording()
            internalRecord?.startRecording()
            audioThread = Thread({ audioLoop() }, "audio-enc").also { it.start() }
        }
    }

    /** @return true nếu file hợp lệ đã được ghi. */
    fun stop(): Boolean {
        running = false
        try { videoCodec.signalEndOfInputStream() } catch (e: Exception) { Log.w(TAG, e) }
        audioThread?.join(3000)
        videoThread?.join(3000)

        virtualDisplay?.release()
        inputSurface?.release()
        listOf(micRecord, internalRecord).forEach {
            try { it?.stop() } catch (_: Exception) {}
            it?.release()
        }
        try { videoCodec.stop() } catch (_: Exception) {}
        videoCodec.release()
        try { audioCodec?.stop() } catch (_: Exception) {}
        audioCodec?.release()

        var ok = false
        synchronized(muxLock) {
            if (muxerStarted) {
                try {
                    muxer.stop()
                    ok = samplesWritten > 0
                } catch (e: Exception) { Log.e(TAG, "muxer stop", e) }
            }
            try { muxer.release() } catch (_: Exception) {}
        }
        return ok
    }

    // ---------------- Video ----------------

    private fun pickVideoSize(w0: Int, h0: Int): Pair<Int, Int> {
        val caps = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .firstOrNull { it.isEncoder && it.supportedTypes.any { t -> t.equals(VIDEO_MIME, true) } }
            ?.getCapabilitiesForType(VIDEO_MIME)?.videoCapabilities

        var scale = 1.0
        // Giới hạn cạnh dài ~1920 để encoder chạy mượt
        val longSide = maxOf(w0, h0)
        if (longSide > 1920) scale = 1920.0 / longSide
        while (true) {
            val w = align16((w0 * scale).toInt())
            val h = align16((h0 * scale).toInt())
            if (caps == null || caps.isSizeSupported(w, h) || scale < 0.3) return Pair(w, h)
            scale *= 0.9
        }
    }

    private fun align16(v: Int) = maxOf(16, v / 16 * 16)

    private fun setupVideo() {
        val bitrate = (videoW * videoH * FPS * 0.15).toInt().coerceIn(2_000_000, 16_000_000)
        val fmt = MediaFormat.createVideoFormat(VIDEO_MIME, videoW, videoH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            // Lặp lại khung cuối khi màn hình đứng yên
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 1_000_000L / FPS)
        }
        videoCodec = MediaCodec.createEncoderByType(VIDEO_MIME)
        videoCodec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        inputSurface = videoCodec.createInputSurface()
        videoCodec.start()
        virtualDisplay = projection.createVirtualDisplay(
            "ScreenRecorder", videoW, videoH, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            inputSurface, null, null
        )
    }

    private fun drainVideo() {
        val info = MediaCodec.BufferInfo()
        var gotKeyFrame = false
        var requestedSync = false
        try {
            while (true) {
                val idx = videoCodec.dequeueOutputBuffer(info, 10_000)
                when {
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrack = addTrack(videoCodec.outputFormat)
                    }
                    idx >= 0 -> {
                        val buf = videoCodec.getOutputBuffer(idx)!!
                        val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        val isKey = info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                        if (!isConfig && info.size > 0 && isMuxerStarted()) {
                            if (!requestedSync) {
                                // Xin khung I ngay khi muxer sẵn sàng để video bắt đầu tức thì
                                videoCodec.setParameters(Bundle().apply {
                                    putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                                })
                                requestedSync = true
                            }
                            if (isKey) gotKeyFrame = true
                            if (gotKeyFrame) writeSample(videoTrack, buf, info)
                        }
                        videoCodec.releaseOutputBuffer(idx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                    !running && idx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        // chờ EOS sau khi signalEndOfInputStream
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "video drain", e)
        }
    }

    // ---------------- Audio ----------------

    @SuppressLint("MissingPermission")
    private fun setupAudio() {
        val channelMask = AudioFormat.CHANNEL_IN_STEREO
        val pcm = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(channelMask)
            .build()
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelMask, AudioFormat.ENCODING_PCM_16BIT)
        val bufSize = maxOf(minBuf, FRAME_SAMPLES * CHANNELS * 2) * 4

        if (audioMode.usesInternal) {
            val cfg = AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
            internalRecord = AudioRecord.Builder()
                .setAudioFormat(pcm)
                .setBufferSizeInBytes(bufSize)
                .setAudioPlaybackCaptureConfig(cfg)
                .build()
        }
        if (audioMode.usesMic) {
            micRecord = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(pcm)
                .setBufferSizeInBytes(bufSize)
                .build()
        }

        val fmt = MediaFormat.createAudioFormat(AUDIO_MIME, SAMPLE_RATE, CHANNELS).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAME_SAMPLES * CHANNELS * 2 * 2)
        }
        audioCodec = MediaCodec.createEncoderByType(AUDIO_MIME).apply {
            configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
    }

    private fun audioLoop() {
        val codec = audioCodec!!
        val n = FRAME_SAMPLES * CHANNELS
        val a = ShortArray(n)
        val b = ShortArray(n)
        val mix = ShortArray(n)
        val info = MediaCodec.BufferInfo()
        var startUs = -1L
        var totalFrames = 0L
        var lastPts = -1L

        try {
            while (running) {
                val readA = internalRecord?.read(a, 0, n, AudioRecord.READ_BLOCKING) ?: 0
                val readB = micRecord?.read(b, 0, n, AudioRecord.READ_BLOCKING) ?: 0
                val count = maxOf(readA, readB)
                if (count <= 0) continue

                for (i in 0 until count) {
                    val sa = if (i < readA) a[i].toInt() else 0
                    val sb = if (i < readB) b[i].toInt() else 0
                    mix[i] = (sa + sb).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                if (startUs < 0) startUs = System.nanoTime() / 1000
                var pts = startUs + totalFrames * 1_000_000L / SAMPLE_RATE
                if (pts <= lastPts) pts = lastPts + 1
                lastPts = pts
                totalFrames += count / CHANNELS

                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    inBuf.order(ByteOrder.nativeOrder()).asShortBuffer().put(mix, 0, count)
                    codec.queueInputBuffer(inIdx, 0, count * 2, pts, 0)
                }
                drainAudio(codec, info, 0)
            }
            // Kết thúc luồng âm thanh
            val inIdx = codec.dequeueInputBuffer(100_000)
            if (inIdx >= 0) {
                codec.queueInputBuffer(inIdx, 0, 0, lastPts + 1, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                var guard = 0
                while (!drainAudio(codec, info, 10_000) && guard++ < 200) { /* chờ EOS */ }
            }
        } catch (e: Exception) {
            Log.e(TAG, "audio loop", e)
        }
    }

    /** @return true khi gặp EOS. */
    private fun drainAudio(codec: MediaCodec, info: MediaCodec.BufferInfo, timeoutUs: Long): Boolean {
        while (true) {
            val idx = codec.dequeueOutputBuffer(info, timeoutUs)
            when {
                idx == MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> audioTrack = addTrack(codec.outputFormat)
                idx >= 0 -> {
                    val buf = codec.getOutputBuffer(idx)!!
                    val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (!isConfig && info.size > 0 && isMuxerStarted()) writeSample(audioTrack, buf, info)
                    codec.releaseOutputBuffer(idx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                }
            }
        }
    }

    // ---------------- Muxer ----------------

    private fun addTrack(format: MediaFormat): Int = synchronized(muxLock) {
        val t = muxer.addTrack(format)
        addedTracks++
        if (addedTracks == expectedTracks) {
            muxer.start()
            muxerStarted = true
        }
        t
    }

    private fun isMuxerStarted() = synchronized(muxLock) { muxerStarted }

    private fun writeSample(track: Int, buf: java.nio.ByteBuffer, info: MediaCodec.BufferInfo) {
        buf.position(info.offset)
        buf.limit(info.offset + info.size)
        synchronized(muxLock) {
            if (!muxerStarted) return
            muxer.writeSampleData(track, buf, info)
            samplesWritten++
        }
    }
}
