package eg.eldabaa.tube.core

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * لصق الأجزاء اللي فضلت بعد قص السكتات بمزج خطي عند كل وصلة (مفيش طقطقة).
 * عند الوصلة بين جزء i وجزء i+1: آخر L عينة من i بتتمزج مع أول L عينة من i+1
 * (L = أقل من [xf] ونص طول كل جزء من الاتنين)، فالناتج بيقصر L عينة عند كل وصلة.
 * المزج بيحصل بس في أطراف الأجزاء، وأطراف الأجزاء بعد القص دايمًا سكوت (نص السكتة المتسابة)،
 * فالكلام نفسه عمره ما يتلمس.
 */
object SilenceSplice {
    /** الأجزاء اللي هتفضل بالعينات: بداية كل جزء وطوله. */
    class Plan(val starts: LongArray, val lengths: LongArray)

    /**
     * db = مستوى كل إطار (fr عينة لكل إطار)، frames = عدد الفريمات الكلي. أي إطار مستواه فوق الحد = كلام ومحفوظ 100%،
     * وأي سكتة أطول من maxGap إطار تتقصّر لـkeepGap.
     */
    fun plan(db: DoubleArray, frames: Long, fr: Int, maxGap: Int, keepGap: Int): Plan {
        val speech = BooleanArray(db.size) { db[it] >= SilencePlanner.SILENCE_DB }
        val map = SilencePlanner.plan(db, speech, maxGap, keepGap)
        val st = ArrayList<Long>(); val ln = ArrayList<Long>()
        for (seg in map.segments) {
            val a = seg.start.toLong() * fr; val b = minOf(frames, seg.end.toLong() * fr)
            if (b > a) { st.add(a); ln.add(b - a) }
        }
        return Plan(st.toLongArray(), ln.toLongArray())
    }

    /** طول المزج عند كل وصلة (عدد الوصلات = عدد الأجزاء - 1). */
    fun joins(lengths: LongArray, xf: Int): IntArray {
        require(xf >= 0)
        if (lengths.size < 2) return IntArray(0)
        return IntArray(lengths.size - 1) { i -> minOf(xf.toLong(), lengths[i] / 2, lengths[i + 1] / 2).toInt() }
    }

    /** مدة الناتج بالفريمات. */
    fun outFrames(lengths: LongArray, xf: Int): Long = lengths.sum() - joins(lengths, xf).sum()

    /** بداية كل جزء في الناتج (فريم 0 من الجزء i بيقع هنا، حتى لو جوه منطقة المزج). */
    fun outBase(lengths: LongArray, xf: Int): LongArray {
        val j = joins(lengths, xf)
        val b = LongArray(lengths.size)
        for (i in 1 until lengths.size) b[i] = b[i - 1] + lengths[i - 1] - j[i - 1]
        return b
    }

    /**
     * read(seg, from, n, dst): يملا dst بـn فريم (عيناتهم متداخلة، [channels] لكل فريم) من الجزء seg بادئ من from.
     * write(buf, n): n فريم جاهزين. بيرجّع عدد الفريمات اللي اتكتبت.
     */
    fun render(lengths: LongArray, xf: Int, channels: Int, chunk: Int = 4096,
               read: (seg: Int, from: Long, n: Int, dst: ShortArray) -> Unit,
               write: (buf: ShortArray, n: Int) -> Unit): Long {
        require(channels >= 1 && chunk >= 1)
        val j = joins(lengths, xf)
        val buf = ShortArray(chunk * channels)
        val a = ShortArray(chunk * channels); val b = ShortArray(chunk * channels)
        var written = 0L
        fun plain(seg: Int, from: Long, to: Long) {
            var p = from
            while (p < to) {
                val n = minOf(chunk.toLong(), to - p).toInt()
                read(seg, p, n, buf); write(buf, n); written += n; p += n
            }
        }
        for (i in lengths.indices) {
            val len = lengths[i]
            val inL = if (i > 0) j[i - 1] else 0
            val outL = if (i < j.size) j[i] else 0
            plain(i, inL.toLong(), len - outL)
            if (outL > 0) {
                // منطقة المزج: آخر outL من i مع أول outL من i+1
                var k = 0
                while (k < outL) {
                    val n = minOf(chunk, outL - k)
                    read(i, len - outL + k, n, a); read(i + 1, k.toLong(), n, b)
                    for (f in 0 until n) {
                        val w = (k + f + 1).toDouble() / (outL + 1)   // بيطلع من 0 لـ1 خطي
                        for (c in 0 until channels) {
                            val x = f * channels + c
                            buf[x] = Math.round(a[x] * (1 - w) + b[x] * w).toInt().coerceIn(-32768, 32767).toShort()
                        }
                    }
                    write(buf, n); written += n; k += n
                }
            }
        }
        return written
    }

    /** مستوى الإطار بالـdB (RMS على كل العينات). */
    fun rmsDb(s: ShortArray, count: Int): Double {
        var sum = 0.0
        for (k in 0 until count) { val v = s[k] / 32768.0; sum += v * v }
        return if (count == 0 || sum == 0.0) -120.0 else 20 * log10(sqrt(sum / count))
    }
}
