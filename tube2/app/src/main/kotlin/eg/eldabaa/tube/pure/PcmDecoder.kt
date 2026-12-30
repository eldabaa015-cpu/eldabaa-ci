package eg.eldabaa.tube.pure

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * بيفك ملف الصوت (m4a/webm/wav) لـPCM 16 بت ستيريو في ملف مؤقت، وكل عينة في مكانها حسب توقيتها
 * (نفس توقيت المشغّل، فالصوت النقي يركب على الصورة بالظبط).
 */
object PcmDecoder {
    data class Result(val sampleRate: Int, val frames: Int)

    fun decode(src: File, out: File, maxSeconds: Int = 3600, cancelled: () -> Boolean = { false }): Result {
        val ex = MediaExtractor(); ex.setDataSource(src.path)
        try {
            val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
            ex.selectTrack(track)
            val fmt = ex.getTrackFormat(track)
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            RandomAccessFile(out, "rw").use { raf ->
                raf.setLength(0)
                var maxFrame = 0L
                fun put(pcm: ByteBuffer, ptsUs: Long, enc: Int) {
                    pcm.order(ByteOrder.LITTLE_ENDIAN)
                    val bytesPer = if (enc == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                    val frames = pcm.remaining() / (bytesPer * ch)
                    val start = Math.round(ptsUs * rate / 1_000_000.0).coerceAtLeast(0)
                    if (start >= maxSeconds.toLong() * rate) return
                    val bb = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
                    for (k in 0 until frames) {
                        fun s(): Float = if (bytesPer == 4) pcm.float else pcm.short / 32768f
                        val l = s(); val r = if (ch >= 2) s() else l
                        repeat(maxOf(0, ch - 2)) { s() }
                        bb.putShort((l.coerceIn(-1f, 1f) * 32767).toInt().toShort()).putShort((r.coerceIn(-1f, 1f) * 32767).toInt().toShort())
                    }
                    bb.flip(); raf.channel.write(bb, start * 4)
                    maxFrame = maxOf(maxFrame, start + frames)
                }
                if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                    val buf = ByteBuffer.allocate(1 shl 16)
                    while (!cancelled()) {
                        buf.clear(); val n = ex.readSampleData(buf, 0); if (n < 0) break
                        buf.limit(n); put(buf, ex.sampleTime, AudioFormat.ENCODING_PCM_16BIT); ex.advance()
                    }
                } else {
                    val codec = MediaCodec.createDecoderByType(mime)
                    codec.configure(fmt, null, null, 0); codec.start()
                    val info = MediaCodec.BufferInfo(); var inDone = false; var enc = AudioFormat.ENCODING_PCM_16BIT
                    try {
                        while (!cancelled()) {
                            if (!inDone) {
                                val i = codec.dequeueInputBuffer(10_000)
                                if (i >= 0) {
                                    val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                                    if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                                    else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                                }
                            }
                            val o = codec.dequeueOutputBuffer(info, 10_000)
                            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                                val of = codec.outputFormat
                                rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                if (of.containsKey(MediaFormat.KEY_PCM_ENCODING)) enc = of.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            } else if (o >= 0) {
                                if (info.size > 0) { val b = codec.getOutputBuffer(o)!!; b.position(info.offset); b.limit(info.offset + info.size); put(b, info.presentationTimeUs, enc) }
                                codec.releaseOutputBuffer(o, false)
                                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                            }
                        }
                    } finally { codec.stop(); codec.release() }
                }
                return Result(rate, maxFrame.toInt())
            }
        } finally { ex.release() }
    }
}
