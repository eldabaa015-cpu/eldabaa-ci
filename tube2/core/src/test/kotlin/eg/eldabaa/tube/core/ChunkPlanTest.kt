package eg.eldabaa.tube.core

import kotlin.math.abs
import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class ChunkPlanTest {
    @Test fun fuzzResumeAfterRandomCuts() = Fuzz.run("استكمال التحميل بعد قطع عشوائي") { r, _ ->
        val total = r.nextLong(0, 5_000_000_000L)
        val chunk = r.nextLong(1, 64L * 1024 * 1024).coerceAtLeast(total / 2000 + 1)
        val done = RangeSet()
        var rounds = 0
        while (true) {
            val miss = done.missing(total, chunk)
            for ((a, b) in miss) check(b > a && b - a <= chunk) { "جزء غلط" }
            val missSum = miss.sumOf { it.second - it.first }
            check(missSum + done.covered() == total) { "المكتمل + الناقص ≠ الحجم ($missSum + ${done.covered()} ≠ $total)" }
            for ((a, b) in miss) for ((f, t) in done.ranges()) check(b <= f || a >= t) { "جزء ناقص متداخل مع مكتمل" }
            if (miss.isEmpty()) break
            // نزّل كام جزء، وآخر واحد يتقطع في النص (النت فصل / التطبيق اتقفل)
            val take = r.nextInt(1, miss.size + 1)
            for ((idx, p) in miss.take(take).withIndex()) {
                val end = if (idx == take - 1 && r.nextBoolean()) p.first + r.nextLong(0, p.second - p.first + 1) else p.second
                done.add(p.first, end)
            }
            rounds++; check(rounds < 100_000) { "مابيخلصش" }
        }
        check(done.covered() == total && (total == 0L || done.ranges() == listOf(0L to total))) { "الملف مش كامل" }
    }

    @Test fun fuzzOverlapMergeNoClick() = Fuzz.run("تقسيم ودمج الصوت للسيرفر من غير طقطقة") { r, _ ->
        val total = r.nextInt(0, 20_000)
        val overlap = r.nextInt(0, 500); val chunk = overlap + r.nextInt(1, 3000)
        val chunks = OverlapChunks.split(total, chunk, overlap)
        var pos = 0
        for ((i, c) in chunks.withIndex()) {
            check(c.start == (if (i == 0) 0 else chunks[i - 1].end - overlap)) { "بداية الجزء غلط" }
            check(c.end > c.start && c.end - c.start <= chunk) { "طول الجزء غلط" }
            pos = c.end
        }
        check(pos == total) { "التغطية ناقصة" }
        val src = FloatArray(total) { r.nextFloat() * 2 - 1 }
        val merged = OverlapChunks.merge(chunks, chunks.map { src.copyOfRange(it.start, it.end) }, total)
        for (k in 0 until total) check(abs(merged[k] - src[k]) < 1e-4f) { "الدمج غيّر الصوت عند $k" }
        val ones = OverlapChunks.merge(chunks, chunks.map { FloatArray(it.end - it.start) { 0.5f } }, total)
        for (k in 0 until total) check(abs(ones[k] - 0.5f) < 1e-5f) { "قفزة في التداخل عند $k" }
    }
}
