package com.baschar.videoplayer.convert

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.VbrMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

data class Mp3ConvertResult(
    val outputFile: File,
    val durationMs: Long,
    val sampleRate: Int,
    val channels: Int,
    val bitrateKbps: Int,
)

/**
 * Converts a video's audio track to a real MP3 file (MPEG-1/2 Layer III) using the jump3r
 * (LGPL-2.1+) pure-Java LAME port. No native binaries, no paid/cloud API.
 * The source file is never modified.
 */
class VideoToMp3Converter(private val context: Context) {

    suspend fun convert(
        sourceUri: Uri,
        outputFile: File,
        bitrateKbps: Int = 192,
        onProgress: (percent: Int) -> Unit = {},
    ): Result<Mp3ConvertResult> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var output: BufferedOutputStream? = null
        var gfp: LameGlobalFlags? = null
        val lame = Lame()
        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                mime.startsWith("audio/")
            } ?: return@withContext Result.failure(IllegalArgumentException("Dieses Video enthält keine Audiospur."))

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val durationMs = (durationUs / 1000L).coerceAtLeast(0L)

            // Fast path: source is already MP3 -> copy raw MPEG audio frames (no re-encode).
            if (mime.equals("audio/mpeg", true)) {
                output = BufferedOutputStream(FileOutputStream(outputFile))
                val buffer = ByteBuffer.allocate(256 * 1024)
                var totalUs = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    val bytes = ByteArray(size)
                    buffer.position(0)
                    buffer.get(bytes, 0, size)
                    output.write(bytes)
                    val sampleUs = extractor.sampleTime
                    if (sampleUs > 0) totalUs = sampleUs
                    extractor.advance()
                    if (durationUs > 0L) onProgress(((totalUs * 100L) / durationUs).toInt().coerceIn(0, 99))
                }
                output.flush()
                val sr = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
                val ch = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
                onProgress(100)
                return@withContext Result.success(Mp3ConvertResult(outputFile, durationMs, sr, ch, bitrateKbps))
            }

            // Decode to PCM then encode as real MP3 via LAME (jump3r).
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            var encoderInitialized = false
            val mp3Buf = ByteArray(8192 + 7200)

            output = BufferedOutputStream(FileOutputStream(outputFile))

            fun ensureEncoder(sr: Int, ch: Int) {
                if (encoderInitialized) return
                sampleRate = sr
                channels = ch.coerceIn(1, 2)
                gfp = lame.lame_init().apply {
                    in_samplerate = sampleRate
                    num_channels = channels
                    out_samplerate = sampleRate
                    brate = bitrateKbps
                    quality = 2
                    mode = if (channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
                    VBR = VbrMode.vbr_off
                    bWriteVbrTag = false
                }
                val rc = lame.lame_init_params(gfp)
                if (rc < 0) throw IllegalStateException("MP3-Encoder konnte nicht initialisiert werden.")
                encoderInitialized = true
            }

            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            var lastProgressUs = 0L

            while (!sawOutputEos) {
                coroutineContext.ensureActive()
                if (!sawInputEos) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(inBuf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            val pts = extractor.sampleTime
                            codec.queueInputBuffer(inIndex, 0, size, pts, 0)
                            extractor.advance()
                            if (pts > 0) lastProgressUs = pts
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (info.size > 0 && outBuf != null) {
                            val pcm = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.get(pcm)
                            val outFormat = runCatching { codec.outputFormat }.getOrNull()
                            val sr = if (outFormat != null && outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) else sampleRate
                            val ch = if (outFormat != null && outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else channels
                            ensureEncoder(sr, ch)
                            encodePcmChunk(pcm, ch, lame, gfp!!, mp3Buf, output)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                        if (durationUs > 0L) onProgress(((lastProgressUs * 100L) / durationUs).toInt().coerceIn(0, 99))
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        val sr = if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) else sampleRate
                        val ch = if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else channels
                        ensureEncoder(sr, ch)
                    }
                    else -> { /* try again */ }
                }
            }

            if (!encoderInitialized) {
                throw IllegalStateException("Audiodaten konnten nicht dekodiert werden.")
            }
            val flushBytes = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
            if (flushBytes > 0) output.write(mp3Buf, 0, flushBytes)
            output.flush()
            onProgress(100)
            Result.success(Mp3ConvertResult(outputFile, durationMs, sampleRate, channels, bitrateKbps))
        } catch (e: Exception) {
            runCatching { output?.flush() }
            runCatching { output?.close() }
            runCatching { if (outputFile.exists()) outputFile.delete() } // only temp output file we created
            Result.failure(e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
            runCatching { output?.close() }
            runCatching { if (gfp != null) lame.lame_close(gfp) }
        }
    }

    private fun encodePcmChunk(
        pcm: ByteArray,
        channels: Int,
        lame: Lame,
        gfp: LameGlobalFlags,
        mp3Buf: ByteArray,
        output: BufferedOutputStream,
    ) {
        if (pcm.isEmpty()) return
        val shorts = ShortArray(pcm.size / 2)
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        val samples = shorts.size / channels.coerceAtLeast(1)
        if (samples <= 0) return
        val leftInt: IntArray
        val rightInt: IntArray
        if (channels <= 1) {
            leftInt = IntArray(samples) { i -> shorts[i].toInt() }
            rightInt = leftInt
        } else {
            leftInt = IntArray(samples)
            rightInt = IntArray(samples)
            var i = 0
            var s = 0
            while (i < samples && s + 1 < shorts.size) {
                leftInt[i] = shorts[s].toInt()
                rightInt[i] = shorts[s + 1].toInt()
                i++; s += 2
            }
        }
        var offset = 0
        val chunk = 4096
        while (offset < samples) {
            val n = minOf(chunk, samples - offset)
            val l = if (offset == 0 && n == samples) leftInt else leftInt.copyOfRange(offset, offset + n)
            val r = if (channels <= 1) l else if (offset == 0 && n == samples) rightInt else rightInt.copyOfRange(offset, offset + n)
            val written = lame.lame_encode_buffer_int(gfp, l, r, n, mp3Buf, 0, mp3Buf.size)
            if (written > 0) output.write(mp3Buf, 0, written)
            offset += n
        }
    }
}
