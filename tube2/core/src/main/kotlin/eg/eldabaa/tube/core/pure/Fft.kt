package eg.eldabaa.tube.core.pure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** FFT مركّب (radix-2) لطول ثابت، بيتعمل مرة ويتعاد استخدامه. */
class Fft(val n: Int) {
    init { require(n >= 2 && n and (n - 1) == 0) { "الطول لازم يكون أُس 2" } }
    private val bits = Integer.numberOfTrailingZeros(n)
    private val rev = IntArray(n) { Integer.reverse(it) ushr (32 - bits) }
    private val cosT = DoubleArray(n / 2) { cos(2 * PI * it / n) }
    private val sinT = DoubleArray(n / 2) { sin(2 * PI * it / n) }

    /** في المكان. inverse=true بيقسم على n. */
    fun transform(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        for (i in 0 until n) { val j = rev[i]; if (j > i) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
        var size = 2
        while (size <= n) {
            val half = size / 2; val step = n / size
            var s = 0
            while (s < n) {
                var k = 0
                for (j in s until s + half) {
                    val wr = cosT[k]; val wi = if (inverse) sinT[k] else -sinT[k]
                    val l = j + half
                    val tr = re[l] * wr - im[l] * wi; val ti = re[l] * wi + im[l] * wr
                    re[l] = re[j] - tr; im[l] = im[j] - ti
                    re[j] += tr; im[j] += ti
                    k += step
                }
                s += size
            }
            size *= 2
        }
        if (inverse) for (i in 0 until n) { re[i] /= n; im[i] /= n }
    }
}
