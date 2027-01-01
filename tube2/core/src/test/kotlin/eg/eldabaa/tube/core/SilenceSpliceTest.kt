package eg.eldabaa.tube.core

import eg.eldabaa.tube.core.Fuzz.check
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class SilenceSpliceTest {
    private class Case(val samples: ShortArray, val frames: Long, val ch: Int, val fr: Int, val speech: BooleanArray, val db: DoubleArray)

    /** كلام/سكوت عشوائي: الكلام كل عينة فيه |x| ≥ 400 (فوق -40 dB)، والسكوت |x| ≤ 100. */
    private fun gen(r: Random, n10: Int, fr: Int, ch: Int, lastLen: Int): Case {
        val frames = if (n10 == 0) 0L else (n10 - 1).toLong() * fr + lastLen
        val speech = BooleanArray(n10)
        var i = 0
        while (i < n10) {
            val sp = r.nextBoolean()
            val len = if (sp) r.nextInt(1, 60) else if (r.nextInt(3) == 0) r.nextInt(20, 400) else r.nextInt(1, 40)
            for (k in i until minOf(n10, i + len)) speech[k] = sp
            i += len
        }
        val s = ShortArray((frames * ch).toInt())
        for (f in 0 until frames.toInt()) {
            val sp = speech[f / fr]
            for (c in 0 until ch) {
                val v = if (sp) r.nextInt(400, 30001) * (if (r.nextBoolean()) 1 else -1) else r.nextInt(-100, 101)
                s[f * ch + c] = v.toShort()
            }
        }
        val db = DoubleArray(n10) { k ->
            val a = k * fr; val b = minOf(frames.toInt(), a + fr)
            SilenceSplice.rmsDb(s.copyOfRange(a * ch, b * ch), (b - a) * ch)
        }
        return Case(s, frames, ch, fr, speech, db)
    }

    private fun run(c: Case, maxGap: Int, keepGap: Int, xf: Int): Pair<SilenceSplice.Plan, ShortArray> {
        val plan = SilenceSplice.plan(c.db, c.frames, c.fr, maxGap, keepGap)
        val out = ShortArray((SilenceSplice.outFrames(plan.lengths, xf) * c.ch).toInt())
        var w = 0
        val n = SilenceSplice.render(plan.lengths, xf, c.ch, chunk = 7,
            read = { seg, from, cnt, dst -> System.arraycopy(c.samples, ((plan.starts[seg] + from) * c.ch).toInt(), dst, 0, cnt * c.ch) },
            write = { buf, cnt -> System.arraycopy(buf, 0, out, w, cnt * c.ch); w += cnt * c.ch })
        check(n * c.ch == out.size.toLong() && w == out.size) { "مدة الناتج $n مش مطابقة للحساب ${out.size / c.ch}" }
        return plan to out
    }

    @Test fun example() {
        // 1ث كلام، 3ث سكوت، 1ث كلام، ستيريو 44100 → السكوت يبقى 0.15ث ناقص 10 مللي مزج
        val r = Random(1)
        val speech = BooleanArray(500) { it !in 100 until 400 }
        val s = ShortArray(500 * 441 * 2) { k -> if (speech[k / 2 / 441]) (r.nextInt(400, 30000)).toShort() else 0 }
        val db = DoubleArray(500) { k -> SilenceSplice.rmsDb(s.copyOfRange(k * 882, (k + 1) * 882), 882) }
        val c = Case(s, 500L * 441, 2, 441, speech, db)
        val (plan, out) = run(c, 20, 15, 441)
        assertEquals(2, plan.lengths.size)
        assertEquals((100 + 15 + 100) * 441 - 441, out.size / 2)
    }

    @Test fun fuzz() = Fuzz.run("قص السكتات بمزج 10 مللي: الكلام 100% محفوظ ومفيش سكتة > 0.20ث ومفيش قفزة عند الوصلة") { r, i ->
        val big = i % 1000 == 0                       // كل 1000 حالة: حالة بمعدل حقيقي 44100
        val fr = if (big) 441 else r.nextInt(1, 9)    // عينات في الإطار (10 مللي)
        val ch = if (r.nextBoolean()) 2 else 1
        val n10 = r.nextInt(0, if (big) 500 else 800)
        val last = if (r.nextInt(4) == 0) r.nextInt(1, fr + 1) else fr
        val c = gen(r, n10, fr, ch, last)
        val app = r.nextInt(10) < 7
        val maxGap = if (app) 20 else r.nextInt(4, 80)
        val keepGap = if (app) 15 else r.nextInt(2, maxGap + 1)
        val xf = fr                                    // 10 مللي = إطار واحد
        // الكاشف نفسه: كل إطار كلام مستواه فوق الحد، وكل سكوت تحته
        for (k in 0 until n10) check((c.db[k] >= SilencePlanner.SILENCE_DB) == c.speech[k]) { "الكاشف غلط عند إطار $k" }
        val (plan, out) = run(c, maxGap, keepGap, xf)
        val L = SilenceSplice.joins(plan.lengths, xf)
        val base = SilenceSplice.outBase(plan.lengths, xf)
        val outN = out.size / ch
        val silentOut = BooleanArray(outN) { true }
        var speechKept = 0L
        for (s in plan.lengths.indices) {
            val len = plan.lengths[s]; val inL = if (s > 0) L[s - 1] else 0; val outL = if (s < L.size) L[s] else 0
            if (s > 0) check(plan.starts[s] > plan.starts[s - 1] + plan.lengths[s - 1]) { "أجزاء متلاصقة من غير قطع" }
            for (k in 0 until len) {
                val o = plan.starts[s] + k
                val sp = c.speech[(o / fr).toInt()]
                val pos = (base[s] + k).toInt()
                if (sp) {
                    speechKept++
                    check(k >= inL && k < len - outL) { "مزج على كلام (جزء $s فريم $k)" }
                    for (q in 0 until ch) check(out[pos * ch + q] == c.samples[(o * ch + q).toInt()]) { "عينة كلام اتغيرت عند $o" }
                    silentOut[pos] = false
                }
            }
            // منطقة المزج: خطية ومحصورة بين الطرفين (مفيش طقطقة)
            for (k in 0 until outL) {
                val pos = (base[s] + len - outL + k).toInt()
                val w = (k + 1).toDouble() / (outL + 1)
                for (q in 0 until ch) {
                    val a = c.samples[((plan.starts[s] + len - outL + k) * ch + q).toInt()].toInt()
                    val b = c.samples[((plan.starts[s + 1] + k) * ch + q).toInt()].toInt()
                    val y = out[pos * ch + q].toInt()
                    check(abs(y - (a * (1 - w) + b * w)) <= 0.5001) { "المزج مش خطي عند $pos" }
                    check(y >= minOf(a, b) && y <= maxOf(a, b)) { "قفزة عند الوصلة $pos" }
                }
            }
        }
        val speechTotal = (0 until c.frames.toInt()).count { c.speech[it / fr] }.toLong()
        check(speechKept == speechTotal) { "الكلام المحفوظ $speechKept من $speechTotal" }
        var run = 0; var worst = 0
        for (p in 0 until outN) { run = if (silentOut[p]) run + 1 else 0; worst = maxOf(worst, run) }
        check(worst <= maxGap * fr) { "سكتة في الناتج طولها $worst عينة > ${maxGap * fr}" }
    }
}
