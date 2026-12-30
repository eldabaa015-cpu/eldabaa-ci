package eg.eldabaa.tube.core.pure

import eg.eldabaa.tube.core.RangeSet

/**
 * تقسيم الصوت لأجزاء مستقلة (كل جزء بيتعالج لوحده وبأي ترتيب) عشان الصوت النقي يدخل جزء جزء
 * من غير ما التشغيل يستنى. كل جزء بياخد [seg] عينة، وبيترمي [margin] من كل ناحية (أطراف الـSTFT)،
 * والأجزاء المتجاورة بتتداخل [ov] عينة وبتتمزج مزج خطي (مفيش طقطقة).
 */
class SegmentPlan(val total: Int, val seg: Int = Spleeter.SEG, val margin: Int = 4096, val ov: Int = 8192) {
    val core = seg - 2 * margin
    val step = core - ov
    init { require(total >= 0 && margin >= 0 && ov >= 0 && step > 0 && ov <= step) { "التداخل لازم يبقى أقل من نص الجزء" } }
    val count: Int = when { total == 0 -> 0; total <= core -> 1; else -> (total - core + step - 1) / step + 1 }

    /** أول عينة في المدخل (ممكن تبقى سالبة = صفر قبل البداية). */
    fun inputStart(i: Int) = i * step - margin
    fun coreStart(i: Int) = i * step
    fun coreEnd(i: Int) = minOf(total, i * step + core)

    /** الجزء اللي فيه العينة دي (أو آخر جزء). */
    fun indexAt(sample: Int): Int = if (count == 0) -1 else (maxOf(0, sample) / step).coerceAtMost(count - 1)

    /** الترتيب: من الجزء اللي فيه مكان التشغيل لقدام، وبعدين اللي قبله من الأقرب للأبعد. */
    fun next(playhead: Int, done: BooleanArray): Int? {
        if (count == 0) return null
        val p = indexAt(playhead)
        for (i in p until count) if (!done[i]) return i
        for (i in p - 1 downTo 0) if (!done[i]) return i
        return null
    }
}

/**
 * بيجمع نواتج الأجزاء (بأي ترتيب) ويكتب كل عينة نهائية مرة واحدة بالظبط، ويقول إيه اللي بقى جاهز.
 * write(start, left, right): بيانات نهائية من start.
 */
class Assembler(private val plan: SegmentPlan, private val write: (Int, FloatArray, FloatArray) -> Unit) {
    val ready = RangeSet()
    private val done = BooleanArray(plan.count)
    private val heads = arrayOfNulls<Pair<FloatArray, FloatArray>>(plan.count)
    private val tails = arrayOfNulls<Pair<FloatArray, FloatArray>>(plan.count)
    val doneFlags: BooleanArray get() = done.copyOf()
    val finished get() = done.all { it }

    /** out = الناتج الكامل للجزء i (طوله seg)، نفس ترتيب المدخل. */
    @Synchronized fun accept(i: Int, left: FloatArray, right: FloatArray) {
        require(left.size == plan.seg && right.size == plan.seg)
        if (done[i]) return
        done[i] = true
        val cs = plan.coreStart(i); val total = plan.total
        val ov = plan.ov
        val hasPrev = i > 0; val hasNext = i < plan.count - 1
        val midStart = if (hasPrev) cs + ov else cs
        val midEnd = if (hasNext) plan.coreStart(i + 1) else plan.coreEnd(i)
        fun slice(a: FloatArray, from: Int, to: Int) = a.copyOfRange(from - plan.inputStart(i), to - plan.inputStart(i))
        val mEnd = minOf(midEnd, total)
        if (mEnd > midStart) emit(midStart, mEnd, slice(left, midStart, mEnd), slice(right, midStart, mEnd))
        if (hasPrev) {
            heads[i] = slice(left, cs, cs + ov) to slice(right, cs, cs + ov)
            if (done[i - 1]) blend(i - 1)
        }
        if (hasNext) {
            val ns = plan.coreStart(i + 1)
            tails[i] = slice(left, ns, ns + ov) to slice(right, ns, ns + ov)
            if (done[i + 1]) blend(i)
        }
    }

    /** المزج بين ذيل الجزء i وراس الجزء i+1. */
    private fun blend(i: Int) {
        val t = tails[i] ?: return; val h = heads[i + 1] ?: return
        val ov = plan.ov; val start = plan.coreStart(i + 1)
        val l = FloatArray(ov); val r = FloatArray(ov)
        for (k in 0 until ov) {
            val w = (k + 0.5f) / ov
            l[k] = t.first[k] * (1 - w) + h.first[k] * w
            r[k] = t.second[k] * (1 - w) + h.second[k] * w
        }
        tails[i] = null; heads[i + 1] = null
        val n = maxOf(0, minOf(plan.total, start + ov) - start)
        emit(start, start + n, l.copyOf(n), r.copyOf(n))
    }

    private fun emit(from: Int, to: Int, l: FloatArray, r: FloatArray) {
        val end = minOf(to, plan.total)
        if (end <= from) return
        write(from, l, r)
        ready.add(from.toLong(), end.toLong())
    }
}

/** الانتقال بين الصوت الأصلي والنقي: الوزن بيتحرك بحد أقصى 1/fade لكل عينة (مفيش طقطقة). */
class MixRamp(private val fade: Int) {
    init { require(fade > 0) }
    var gain = 0.0f
        private set
    fun reset() { gain = 0f }
    /** target(k) = هل العينة k لازم تبقى نقي. بيكتب الوزن لكل عينة في out. */
    fun run(n: Int, out: FloatArray, target: (Int) -> Boolean) {
        val d = 1f / fade
        for (k in 0 until n) {
            gain = if (target(k)) minOf(1f, gain + d) else maxOf(0f, gain - d)
            out[k] = gain
        }
    }
}
