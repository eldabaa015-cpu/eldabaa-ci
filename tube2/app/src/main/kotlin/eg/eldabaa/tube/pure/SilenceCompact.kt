package eg.eldabaa.tube.pure

import eg.eldabaa.tube.core.SilencePlanner
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * قص السكتات الطويلة في الصوت النقي (تعليمة عمرو: زي متولي، أقصى سكوت حوالي 0.15–0.20 ث).
 * الكلام عمره ما يتقص: أي إطار 10 مللي فوق -40 dB محفوظ. بيرجّع عدد الفريمات بعد القص.
 */
object SilenceCompact {
    const val MAX_GAP = 20   // 0.20 ث
    const val KEEP_GAP = 15  // 0.15 ث تفضل بين الجملتين

    fun compact(pcm: File, frames: Int, out: File, rate: Int = 44100): Int {
        val fr = rate / 100
        val n = (frames + fr - 1) / fr
        val db = DoubleArray(n)
        RandomAccessFile(pcm, "r").channel.use { ch ->
            val bb = ByteBuffer.allocate(fr * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (k in 0 until n) {
                bb.clear(); var p = k.toLong() * fr * 4
                while (bb.hasRemaining()) { val r = ch.read(bb, p); if (r <= 0) break; p += r }
                bb.flip(); var s = 0.0; var c = 0
                while (bb.remaining() >= 4) { val l = bb.short / 32768.0; val r = bb.short / 32768.0; s += l * l + r * r; c += 2 }
                db[k] = if (c == 0 || s == 0.0) -120.0 else 20 * log10(sqrt(s / c))
            }
        }
        val speech = BooleanArray(n) { db[it] >= SilencePlanner.SILENCE_DB }
        val map = SilencePlanner.plan(db, speech, MAX_GAP, KEEP_GAP)
        var written = 0
        RandomAccessFile(pcm, "r").channel.use { src -> RandomAccessFile(out, "rw").channel.use { dst ->
            dst.truncate(0); var w = 0L
            for (seg in map.segments) {
                val a = seg.start.toLong() * fr; val b = minOf(frames.toLong(), seg.end.toLong() * fr)
                if (b <= a) continue
                var p = a * 4; val end = b * 4
                while (p < end) { val m = src.transferTo(p, end - p, dst); if (m <= 0) break; p += m }
                w += (b - a); 
            }
            written = w.toInt()
        } }
        return written
    }
}
