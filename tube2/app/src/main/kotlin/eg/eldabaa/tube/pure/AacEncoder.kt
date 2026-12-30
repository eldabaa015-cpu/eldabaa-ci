package eg.eldabaa.tube.pure

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/** بيحوّل الصوت النقي (PCM 44100 ستيريو) لملف m4a (AAC) عشان يتحمل لوحده أو يتلزق على الفيديو. */
object AacEncoder {
    fun encode(pcm: File, frames: Int, out: File, rate: Int = 44100, bitrate: Int = 160_000) {
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); codec.start()
        val mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1; var started = false
        val info = MediaCodec.BufferInfo()
        val src = RandomAccessFile(pcm, "r").channel
        try {
            val totalBytes = frames.toLong() * 4
            var pos = 0L; var inDone = false
            while (true) {
                if (!inDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!; buf.clear()
                        val want = minOf(buf.capacity().toLong() / 4 * 4, totalBytes - pos).toInt()
                        if (want <= 0) { codec.queueInputBuffer(i, 0, 0, pos / 4 * 1_000_000 / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else {
                            buf.limit(want)
                            var got = 0; while (got < want) { val k = src.read(buf, pos + got); if (k <= 0) break; got += k }
                            if (got < want) { while (buf.hasRemaining()) buf.put(0) } // ملف ناقص: سكوت
                            codec.queueInputBuffer(i, 0, want, pos / 4 * 1_000_000 / rate, 0)
                            pos += want
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(codec.outputFormat); mux.start(); started = true }
                else if (o >= 0) {
                    val b: ByteBuffer = codec.getOutputBuffer(o)!!
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && started) { b.position(info.offset); b.limit(info.offset + info.size); mux.writeSampleData(track, b, info) }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            src.close(); runCatching { codec.stop() }; codec.release()
            if (started) runCatching { mux.stop() }
            runCatching { mux.release() }
        }
    }
}
