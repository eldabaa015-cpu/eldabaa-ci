package eg.eldabaa.tube.core.pure

import eg.eldabaa.tube.core.Fuzz
import eg.eldabaa.tube.core.Fuzz.check
import kotlin.math.abs
import kotlin.test.Test

class MuteGuardTest {
    @Test fun fuzzNeverMutes() = Fuzz.run("شيل الموسيقى عمره ما يكتم الصوت") { r, _ ->
        val window = r.nextInt(50, 600); val n = r.nextInt(0, 6000)
        val orig = FloatArray(n) { (r.nextFloat() * 2 - 1) * (if (r.nextInt(10) == 0) 0.0005f else 0.5f) }
        // النقي: أجزاء مكتومة عشوائية وأجزاء سليمة
        val muteFrom = r.nextInt(0, n + 1); val muteTo = r.nextInt(muteFrom, n + 1)
        val pure = FloatArray(n) { k -> if (k in muteFrom until muteTo) orig[k] * 0.001f else orig[k] * 0.8f }
        val before = pure.copyOf()
        MuteGuard.apply(pure, orig, window)
        val wins = (n + window - 1) / window
        for (w in 0 until wins) {
            val a = w * window; val b = minOf(n, a + window)
            val o = MuteGuard.rms(orig, a, b); val p = MuteGuard.rms(pure, a, b)
            if (o > 0.00316) check(p >= 0.0316 * o * 0.999) { "نافذة $w لسه مكتومة: $p قصاد $o" }
        }
        // النوافذ السليمة ما اتلمستش (بعيد عن حدود المزج)
        for (k in 0 until n) {
            val w = k / window; val a = w * window; val b = minOf(n, a + window)
            val o = MuteGuard.rms(orig, a, b); val p = MuteGuard.rms(before, a, b)
            val wasBad = o > 0.00316 && p < 0.0316 * o
            val nearEdge = k - a < 1024 || b - k <= 1024
            if (!wasBad && !nearEdge) check(abs(pure[k] - before[k]) < 1e-6f) { "غيّر جزء سليم عند $k" }
        }
    }
}
