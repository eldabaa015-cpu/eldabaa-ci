package eg.eldabaa.tube.pure

import eg.eldabaa.tube.core.SilenceSplice
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * قص السكتات الطويلة في الصوت النقي (تعليمة عمرو: زي متولي، أقصى سكوت حوالي 0.15–0.20 ث).
 * الكلام عمره ما يتقص: أي إطار 10 مللي فوق -40 dB محفوظ. وعند كل وصلة مزج خطي 10 مللي (مفيش طقطقة).
 * بيرجّع عدد الفريمات بعد القص. نفس المنطق مختبر في core (SilenceSpliceTest).
 */
object SilenceCompact {
    const val MAX_GAP = 20   // 0.20 ث
    const val KEEP_GAP = 15  // 0.15 ث تفضل بين الجملتين

    fun compact(pcm: File, frames: Int, out: File, rate: Int = 44100): Int {
        val fr = rate / 100
        val n = (frames + fr - 1) / fr
        val db = DoubleArray(n)
        val tmp = ShortArray(fr * 2)
        RandomAccessFile(pcm, "r").channel.use { ch ->
            val bb = ByteBuffer.allocate(fr * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (k in 0 until n) {
                bb.clear(); var p = k.toLong() * fr * 4
                while (bb.hasRemaining()) { val r = ch.read(bb, p); if (r <= 0) break; p += r }
                bb.flip(); var c = 0
                while (bb.remaining() >= 2 && c < tmp.size) tmp[c++] = bb.short
                db[k] = SilenceSplice.rmsDb(tmp, c)
            }
        }
        val plan = SilenceSplice.plan(db, frames.toLong(), fr, MAX_GAP, KEEP_GAP)
        var written = 0L
        RandomAccessFile(pcm, "r").channel.use { src -> RandomAccessFile(out, "rw").channel.use { dst ->
            dst.truncate(0)
            var rb = ByteBuffer.allocate(0).order(ByteOrder.LITTLE_ENDIAN)
            var wb = ByteBuffer.allocate(0).order(ByteOrder.LITTLE_ENDIAN)
            written = SilenceSplice.render(plan.lengths, fr, 2,
                read = { seg, from, cnt, into ->
                    if (rb.capacity() < cnt * 4) rb = ByteBuffer.allocate(cnt * 4).order(ByteOrder.LITTLE_ENDIAN)
                    rb.clear(); rb.limit(cnt * 4)
                    var p = (plan.starts[seg] + from) * 4
                    while (rb.hasRemaining()) { val r = src.read(rb, p); if (r <= 0) break; p += r }
                    rb.flip(); var k = 0
                    while (rb.remaining() >= 2) into[k++] = rb.short
                    while (k < cnt * 2) into[k++] = 0   // ملف ناقص: سكوت
                },
                write = { buf, cnt ->
                    if (wb.capacity() < cnt * 4) wb = ByteBuffer.allocate(cnt * 4).order(ByteOrder.LITTLE_ENDIAN)
                    wb.clear()
                    for (k in 0 until cnt * 2) wb.putShort(buf[k])
                    wb.flip(); while (wb.hasRemaining()) dst.write(wb)
                })
        } }
        return written.toInt()
    }
}
