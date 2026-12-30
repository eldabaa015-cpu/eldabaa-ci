package eg.eldabaa.tube.core.pure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** تغيير معدل العينات بفلتر sinc بنافذة Blackman (48000 ⇄ 44100 مثلًا). */
object Resampler {
    private const val ZC = 16
    /** start = مكان أول عينة ناتجة جوه المدخل (بعينات المدخل، ممكن كسر). */
    fun resample(x: FloatArray, from: Int, to: Int, outLen: Int = ((x.size.toLong() * to + from - 1) / from).toInt(), start: Double = 0.0): FloatArray {
        if (from == to && start == 0.0) return x.copyOf(outLen)
        val ratio = to.toDouble() / from
        val cutoff = 0.97 * minOf(1.0, ratio)  // نسبة من تردد نايكويست الأقل
        val half = (ZC / cutoff).toInt() + 1
        val out = FloatArray(outLen)
        for (j in 0 until outLen) {
            val t = start + j / ratio
            val c = floor(t).toInt()
            var acc = 0.0; var wsum = 0.0
            for (i in c - half + 1..c + half) {
                val d = t - i
                val w = kernel(d, cutoff, half.toDouble())
                wsum += w
                if (i in x.indices) acc += x[i] * w
            }
            out[j] = if (wsum != 0.0) (acc / wsum).toFloat() else 0f
        }
        return out
    }
    private fun kernel(d: Double, fc: Double, half: Double): Double {
        if (kotlin.math.abs(d) >= half) return 0.0
        val s = if (d == 0.0) 1.0 else sin(PI * fc * d) / (PI * fc * d)
        val z = (d + half) / (2 * half)
        val win = 0.42 - 0.5 * cos(2 * PI * z) + 0.08 * cos(4 * PI * z)
        return s * win
    }
}
