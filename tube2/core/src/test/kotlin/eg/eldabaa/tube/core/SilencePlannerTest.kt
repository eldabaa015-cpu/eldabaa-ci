package eg.eldabaa.tube.core

import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class SilencePlannerTest {
    @Test fun example() {
        // كلام 1ث، سكوت 3ث، كلام 1ث → السكوت يبقى 0.25ث
        val db = DoubleArray(500) { if (it in 100 until 400) -60.0 else -10.0 }
        val sp = BooleanArray(500) { it !in 100 until 400 }
        val m = SilencePlanner.plan(db, sp)
        assertEquals(100 + 25 + 100, m.outFrames)
    }

    @Test fun fuzzInvariants() = Fuzz.run("قص السكتات: الكلام محفوظ 100% ومفيش سكتة > 0.7ث") { r, _ ->
        val n = r.nextInt(0, 3000)
        val db = DoubleArray(n); val sp = BooleanArray(n)
        var i = 0
        while (i < n) {
            val len = r.nextInt(1, 400); val kind = r.nextInt(4)
            for (k in i until minOf(n, i + len)) {
                when (kind) {
                    0 -> { sp[k] = true; db[k] = r.nextDouble(-70.0, -5.0) }  // كلام حتى لو واطي
                    1 -> { db[k] = r.nextDouble(-90.0, -40.01) }              // سكوت
                    2 -> { db[k] = r.nextDouble(-39.9, -3.0) }                // صوت مش كلام (يفضل)
                    else -> { db[k] = r.nextDouble(-90.0, 0.0); sp[k] = r.nextInt(5) == 0 }
                }
            }
            i += len
        }
        val maxGap = r.nextInt(10, 120); val keepGap = r.nextInt(0, maxGap + 1)
        val m = SilencePlanner.plan(db, sp, maxGap, keepGap)
        val kept = BooleanArray(n)
        var prevEnd = -1
        for (s in m.segments) { check(s.start > prevEnd && s.end > s.start) { "أجزاء متداخلة" }; for (k in s.start until s.end) kept[k] = true; prevEnd = s.end }
        var keptCount = 0; var run = 0
        for (k in 0 until n) {
            if (sp[k]) check(kept[k]) { "إطار كلام اتقص عند $k" }
            if (!kept[k]) continue
            keptCount++
            val silent = !sp[k] && db[k] < SilencePlanner.SILENCE_DB
            run = if (silent) run + 1 else 0
            check(run <= maxGap) { "سكتة طولها $run > $maxGap" }
        }
        check(keptCount == m.outFrames) { "مدة الناتج غلط" }
        var last = -1
        for (k in 0 until n) {
            val o = m.toOut(k); check(o >= last && o in 0..m.outFrames) { "الخريطة مش مرتبة عند $k" }; last = o
            if (kept[k]) check(m.toOrig(o) == k) { "رجوع الخريطة غلط عند $k" }
        }
    }
}
