package eg.eldabaa.tube.core.pure

import eg.eldabaa.tube.core.Fuzz
import eg.eldabaa.tube.core.Fuzz.check
import kotlin.math.*
import kotlin.random.Random
import kotlin.test.Test

class PureTest {
    @Test fun fuzzFft() = Fuzz.run("FFT مطابق للتعريف + رجوع بدون فقد") { r, _ ->
        val n = 1 shl r.nextInt(1, 7) // 2..64 مقارنة بالتعريف
        val re = DoubleArray(n) { r.nextDouble(-1.0, 1.0) }; val im = DoubleArray(n) { r.nextDouble(-1.0, 1.0) }
        val a = re.copyOf(); val b = im.copyOf()
        Fft(n).transform(a, b, false)
        for (k in 0 until n) {
            var sr = 0.0; var si = 0.0
            for (t in 0 until n) { val ang = -2 * PI * k * t / n; sr += re[t] * cos(ang) - im[t] * sin(ang); si += re[t] * sin(ang) + im[t] * cos(ang) }
            check(abs(sr - a[k]) < 1e-9 && abs(si - b[k]) < 1e-9) { "FFT غلط n=$n k=$k" }
        }
        Fft(n).transform(a, b, true)
        for (t in 0 until n) check(abs(a[t] - re[t]) < 1e-12 && abs(b[t] - im[t]) < 1e-12) { "الرجوع غيّر الإشارة" }
    }

    /** نفس الجزء بيتعالج بأي ترتيب ومرات مكررة: كل عينة بتتكتب مرة واحدة والناتج = الأصل، والجاهز = اللي اتكتب. */
    @Test fun fuzzSegmentsAnyOrder() = Fuzz.run("أجزاء الصوت النقي بأي ترتيب: كل عينة مرة واحدة ومفيش قفزة") { r, _ ->
        val margin = r.nextInt(0, 40); val ov = r.nextInt(0, 80)
        val seg = 2 * margin + 2 * ov + r.nextInt(1, 300)
        val total = r.nextInt(0, 4000)
        val plan = SegmentPlan(total, seg, margin, ov)
        val sig = FloatArray(total) { r.nextFloat() * 2 - 1 }
        val writes = IntArray(total); val out = FloatArray(total)
        val asm = Assembler(plan) { s, l, rr ->
            check(l.size == rr.size) { "يمين وشمال مختلفين" }
            for (k in l.indices) { writes[s + k]++; out[s + k] = l[k]; check(rr[k] == l[k]) { "القناتين اتلخبطوا" } }
        }
        fun input(i: Int) = FloatArray(seg) { j -> val t = plan.inputStart(i) + j; if (t in 0 until total) sig[t] else 0f }
        val done = BooleanArray(plan.count)
        var playhead = r.nextInt(0, total + 1)
        var steps = 0
        while (true) {
            if (r.nextInt(5) == 0) playhead = r.nextInt(0, total + 1) // المستخدم قدّم أو رجّع
            val i = plan.next(playhead, done) ?: break
            check(!done[i]) { "رجّع جزء خلصان" }
            if (steps == 0 && total > 0) check(i == plan.indexAt(playhead)) { "أول جزء مش اللي فيه التشغيل" }
            val x = input(i); asm.accept(i, x, x.copyOf()); done[i] = true
            if (r.nextInt(4) == 0) asm.accept(i, x, x.copyOf()) // تكرار لازم ما يأثرش
            for (k in 0 until total) check(writes[k] <= 1) { "عينة $k اتكتبت مرتين" }
            val readySum = asm.ready.covered(); check(readySum == writes.count { it == 1 }.toLong()) { "الجاهز ≠ اللي اتكتب" }
            steps++; check(steps <= plan.count) { "أجزاء أكتر من العدد" }
        }
        check(asm.finished) { "ما خلصش" }
        for (k in 0 until total) { check(writes[k] == 1) { "عينة $k ما اتكتبتش" }; check(abs(out[k] - sig[k]) < 1e-5f) { "الناتج اتغير عند $k" } }
        check(total == 0 || asm.ready.ranges() == listOf(0L to total.toLong())) { "الجاهز مش كامل" }
    }

    @Test fun fuzzMixRampNoClick() = Fuzz.run("التحويل بين الأصلي والنقي من غير طقطقة") { r, _ ->
        val fade = r.nextInt(1, 600); val ramp = MixRamp(fade)
        var prev = 0f; val buf = FloatArray(512)
        repeat(r.nextInt(1, 20)) {
            if (r.nextInt(6) == 0) { ramp.reset(); prev = 0f } // تقديم = بداية جديدة من الأصلي
            val n = r.nextInt(0, 512); val on = BooleanArray(n) { r.nextInt(8) != 0 }
            val flip = r.nextBoolean()
            ramp.run(n, buf) { k -> if (flip) on[k] else !on[k] }
            for (k in 0 until n) {
                check(buf[k] in 0f..1f) { "الوزن برّه 0..1" }
                check(abs(buf[k] - prev) <= 1f / fade + 1e-6f) { "قفزة ${buf[k] - prev} أكبر من 1/$fade" }
                prev = buf[k]
            }
        }
        val n = fade + 1; val big = FloatArray(n); ramp.run(n, big) { true }
        check(big[n - 1] == 1f) { "ما وصلش للنقي بعد $fade عينة" }
    }

    @Test fun fuzzResampler() = Fuzz.run("تغيير معدل العينات (48000 ⇄ 44100) من غير ما يبوّظ الصوت") { r, _ ->
        val (from, to) = listOf(48000 to 44100, 44100 to 48000, 22050 to 44100, 32000 to 44100).random(r)
        val f = r.nextDouble(50.0, 0.4 * minOf(from, to)); val amp = r.nextDouble(0.05, 1.0); val ph = r.nextDouble(0.0, 2 * PI)
        val n = r.nextInt(200, 600)
        val x = FloatArray(n) { (amp * sin(2 * PI * f * it / from + ph)).toFloat() }
        val st = if (r.nextBoolean()) 0.0 else r.nextDouble(0.0, 50.0)
        val y = if (st == 0.0) Resampler.resample(x, from, to) else Resampler.resample(x, from, to, ((n - st) * to / from).toInt(), st)
        if (st == 0.0) check(y.size == ((n.toLong() * to + from - 1) / from).toInt()) { "الطول غلط" }
        // نقارن جوه الإشارة بعيد عن الأطراف
        var err = 0.0; var cnt = 0
        for (j in 60 until y.size - 60) { val e = amp * sin(2 * PI * f * (st + j.toDouble() * from / to) / from + ph); err = maxOf(err, abs(y[j] - e)); cnt++ }
        check(err < 0.012 * amp + 1e-4) { "خطأ $err عند تردد $f ($from→$to)" }
    }

    /** ماسك = 1 لازم يرجّع نفس الصوت (لحد 11 كيلو هرتز): يثبت إن الـSTFT والرجوع والتطبيع مظبوطين. */
    @Test fun spleeterIdentityMask() {
        val r = Random(7)
        val sp = Spleeter(object : MaskNet {
            override fun vocals(x: FloatArray) = x.copyOf()
            override fun accompaniment(x: FloatArray) = FloatArray(x.size)
        })
        repeat(3) { rep ->
            val fs = DoubleArray(6) { r.nextDouble(60.0, 9000.0) }
            val l = FloatArray(Spleeter.SEG) { t -> fs.sumOf { sin(2 * PI * it * t / 44100) }.toFloat() / 6 }
            val rr = FloatArray(Spleeter.SEG) { r.nextFloat() * 0f + l[it] * 0.5f }
            val (vl, vr) = sp.separate(l, rr)
            var e = 0.0
            for (t in Spleeter.N_FFT until Spleeter.SEG - Spleeter.N_FFT) e = maxOf(e, abs((vl[t] - l[t]).toDouble()), abs((vr[t] - rr[t]).toDouble()))
            println("RESULT ماسك=1 يرجّع نفس الصوت (تجربة ${rep + 1}): أقصى فرق $e")
            check(e < 2e-3) { "الصوت اتغير: $e" }
        }
    }
}
