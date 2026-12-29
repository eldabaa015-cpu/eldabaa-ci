package eg.eldabaa.tube.core

/**
 * قص السكتات: الكلام عمره ما يتقص، وأي سكتة أطول من [maxGapFrames] تتقصّر لـ[keepGapFrames]
 * (نصها قبل ونصها بعد) عشان مايبانش مونتاج. الإطار = 10 مللي ثانية.
 */
data class KeepSegment(val start: Int, val end: Int) // [start, end) بالإطارات الأصلية

class TimeMap(val segments: List<KeepSegment>) {
    private val outStart = IntArray(segments.size)
    val outFrames: Int
    init {
        var acc = 0
        segments.forEachIndexed { i, s -> outStart[i] = acc; acc += s.end - s.start }
        outFrames = acc
    }
    /** موضع أصلي → موضع بعد القص (لو جوه جزء اتشال يروح لأول الجزء اللي بعده). */
    fun toOut(orig: Int): Int {
        var lo = 0; var hi = segments.size - 1; var ans = segments.size
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (segments[m].end > orig) { ans = m; hi = m - 1 } else lo = m + 1 }
        if (ans == segments.size) return outFrames
        val s = segments[ans]
        return outStart[ans] + maxOf(0, orig - s.start)
    }
    /** موضع بعد القص → موضع أصلي. */
    fun toOrig(out: Int): Int {
        if (segments.isEmpty()) return 0
        val o = out.coerceIn(0, outFrames)
        var lo = 0; var hi = segments.size - 1
        while (lo < hi) { val m = (lo + hi + 1) ushr 1; if (outStart[m] <= o) lo = m else hi = m - 1 }
        return segments[lo].start + minOf(o - outStart[lo], segments[lo].end - segments[lo].start)
    }
}

object SilencePlanner {
    const val SILENCE_DB = -40.0
    const val MAX_GAP_FRAMES = 70   // 0.7 ث
    const val KEEP_GAP_FRAMES = 25  // 0.25 ث تفضل بين الجملتين

    /** frameDb: مستوى كل إطار. speech: كاشف الكلام (VAD). أي إطار كلام = محفوظ مهما كان واطي. */
    fun plan(frameDb: DoubleArray, speech: BooleanArray, maxGap: Int = MAX_GAP_FRAMES, keepGap: Int = KEEP_GAP_FRAMES): TimeMap {
        require(frameDb.size == speech.size) { "طول الإطارات مختلف" }
        require(keepGap in 0..maxGap)
        val n = frameDb.size
        val silent = BooleanArray(n) { !speech[it] && frameDb[it] < SILENCE_DB }
        val keep = BooleanArray(n) { true }
        var i = 0
        while (i < n) {
            if (!silent[i]) { i++; continue }
            var j = i; while (j < n && silent[j]) j++
            val len = j - i
            if (len > maxGap) {
                val head = keepGap / 2; val tail = keepGap - head
                for (k in i + head until j - tail) keep[k] = false
            }
            i = j
        }
        val segs = ArrayList<KeepSegment>()
        i = 0
        while (i < n) {
            if (!keep[i]) { i++; continue }
            var j = i; while (j < n && keep[j]) j++
            segs.add(KeepSegment(i, j)); i = j
        }
        return TimeMap(segs)
    }
}
