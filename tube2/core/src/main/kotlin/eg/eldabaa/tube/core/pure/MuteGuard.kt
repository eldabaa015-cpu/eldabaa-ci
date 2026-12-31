package eg.eldabaa.tube.core.pure

import kotlin.math.sqrt

/**
 * ممنوع الكتم: لو الصوت النقي لجزء طلع شبه صفر والأصلي فيه صوت، بنرجّع الأصلي للجزء ده
 * (أحسن ما الفيديو يبقى صامت). بنقيس في نوافذ صغيرة (نص ثانية) عشان ما يعدّيش كتم في النص.
 */
object MuteGuard {
    /** الحد: النقي أقل من ‎-30 dB من الأصلي، والأصلي نفسه مسموع (أعلى من ‎-50 dBFS). */
    private const val RATIO = 0.0316
    private const val AUDIBLE = 0.00316

    fun rms(x: FloatArray, from: Int, to: Int): Double {
        var s = 0.0; for (k in from until to) s += x[k].toDouble() * x[k]
        return if (to > from) sqrt(s / (to - from)) else 0.0
    }

    /**
     * بيعدّل pure في مكانه: أي نافذة النقي فيها مكتوم والأصلي مسموع بتتاخد من الأصلي بمزج ناعم على الأطراف.
     * بيرجع عدد النوافذ اللي اترجعت للأصلي.
     */
    fun apply(pure: FloatArray, orig: FloatArray, window: Int = 22050): Int {
        require(pure.size == orig.size && window > 0)
        val n = pure.size
        val wins = (n + window - 1) / window
        val bad = BooleanArray(wins) { w ->
            val a = w * window; val b = minOf(n, a + window)
            val o = rms(orig, a, b); val p = rms(pure, a, b)
            o > AUDIBLE && p < RATIO * o
        }
        if (bad.none { it }) return 0
        // وزن الأصلي لكل عينة: 1 جوه النوافذ المكتومة، ومزج خطي 1024 عينة على الحدود
        val fade = minOf(1024, window / 2).coerceAtLeast(1)
        for (k in 0 until n) {
            val w = k / window
            var g = if (bad[w]) 1f else 0f
            if (!bad[w]) {
                val a = w * window; val b = minOf(n, a + window)
                if (w > 0 && bad[w - 1] && k - a < fade) g = maxOf(g, 1f - (k - a + 0.5f) / fade)
                if (w + 1 < wins && bad[w + 1] && b - k <= fade) g = maxOf(g, 1f - (b - k - 0.5f) / fade)
            }
            if (g > 0f) pure[k] = g * orig[k] + (1 - g) * pure[k]
        }
        return bad.count { it }
    }
}
