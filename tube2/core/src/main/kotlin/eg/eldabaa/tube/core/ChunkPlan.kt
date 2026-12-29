package eg.eldabaa.tube.core

/** استكمال التحميل: المكتمل مجموعة مديات [from, to). الناقص = الباقي بالترتيب، مقسوم بحد أقصى. */
class RangeSet {
    private val r = java.util.TreeMap<Long, Long>() // from -> to
    fun add(from: Long, to: Long) {
        if (to <= from) return
        var f = from; var t = to
        r.floorEntry(f)?.let { if (it.value >= f) { f = it.key; t = maxOf(t, it.value) } }
        while (true) {
            val e = r.ceilingEntry(f) ?: break
            if (e.key > t) break
            t = maxOf(t, e.value); r.remove(e.key)
        }
        r[f] = t
    }
    fun covered(): Long = r.entries.sumOf { it.value - it.key }
    fun ranges(): List<Pair<Long, Long>> = r.entries.map { it.key to it.value }
    fun missing(total: Long, maxChunk: Long): List<Pair<Long, Long>> {
        require(maxChunk > 0)
        val out = ArrayList<Pair<Long, Long>>()
        var pos = 0L
        fun gap(a: Long, b: Long) { var x = a; while (x < b) { val y = minOf(b, x + maxChunk); out.add(x to y); x = y } }
        for ((f, t) in r) { if (f > pos) gap(pos, minOf(f, total)); pos = maxOf(pos, t) }
        if (pos < total) gap(pos, total)
        return out
    }
}

/** تقسيم الصوت لأجزاء للسيرفر بتداخل ثابت، ودمج الناتج بمزج خطي في منطقة التداخل. */
object OverlapChunks {
    data class Chunk(val start: Int, val end: Int)

    fun split(totalSamples: Int, chunk: Int, overlap: Int): List<Chunk> {
        require(chunk > overlap && overlap >= 0 && totalSamples >= 0)
        if (totalSamples == 0) return emptyList()
        val out = ArrayList<Chunk>(); var s = 0
        while (true) {
            val e = minOf(totalSamples, s + chunk)
            out.add(Chunk(s, e))
            if (e == totalSamples) break
            s = e - overlap
        }
        return out
    }

    /** parts[i] طوله = طول chunk i. الناتج بطول الأصل بالظبط، وفي التداخل مزج خطي من غير قفزة. */
    fun merge(chunks: List<Chunk>, parts: List<FloatArray>, totalSamples: Int): FloatArray {
        require(chunks.size == parts.size)
        val out = FloatArray(totalSamples)
        val w = FloatArray(totalSamples)
        for ((i, c) in chunks.withIndex()) {
            val p = parts[i]; require(p.size == c.end - c.start)
            val prevEnd = if (i > 0) chunks[i - 1].end else c.start
            val nextStart = if (i + 1 < chunks.size) chunks[i + 1].start else c.end
            for (k in c.start until c.end) {
                var g = 1f
                if (k < prevEnd) g = minOf(g, (k - c.start + 0.5f) / (prevEnd - c.start))
                if (k >= nextStart) g = minOf(g, (c.end - k - 0.5f) / (c.end - nextStart))
                out[k] += p[k - c.start] * g; w[k] += g
            }
        }
        for (k in 0 until totalSamples) if (w[k] > 0f) out[k] /= w[k]
        return out
    }
}
