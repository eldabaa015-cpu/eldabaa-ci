package eg.eldabaa.tube.core.pure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/** الشبكة نفسها (ONNX على التليفون أو على الكمبيوتر). المدخل والمخرج [2][512][1024] مفرودين. */
interface MaskNet {
    fun vocals(x: FloatArray): FloatArray
    fun accompaniment(x: FloatArray): FloatArray
}

/**
 * Spleeter بصوتين (كلام / موسيقى). بياخد جزء ثابت الطول (512 فريم) ويرجّع الكلام بس بنفس الطول.
 * نفس حسابات sherpa-onnx: STFT 4096 / 1024 بنافذة hann، ماسك = v² / (v² + a²).
 */
class Spleeter(private val net: MaskNet) {
    companion object {
        const val SR = 44100
        const val N_FFT = 4096
        const val HOP = 1024
        const val FRAMES = 512
        const val BINS = 1024
        /** طول المدخل بالعينات = (512 − 1) × 1024 + 4096 */
        const val SEG = (FRAMES - 1) * HOP + N_FFT
        private val WIN = DoubleArray(N_FFT) { 0.5 - 0.5 * cos(2 * PI * it / N_FFT) }
        /** مجموع مربع النافذة لكل عينة (للـoverlap-add) */
        private val NORM = DoubleArray(SEG).also { n -> for (f in 0 until FRAMES) for (k in 0 until N_FFT) n[f * HOP + k] += WIN[k] * WIN[k] }
    }

    private val fft = Fft(N_FFT)
    private val half = N_FFT / 2 + 1
    // بنعيد استخدام نفس الذاكرة لكل جزء (من غير ما نحجز 40 ميجا كل 12 ثانية)
    private val sRe = Array(2) { Array(FRAMES) { DoubleArray(half) } }
    private val sIm = Array(2) { Array(FRAMES) { DoubleArray(half) } }
    private val mag = FloatArray(2 * FRAMES * BINS)
    private val acc = DoubleArray(SEG)

    /** left/right طولهم SEG بالظبط. الناتج: كلام يسار وكلام يمين. */
    fun separate(left: FloatArray, right: FloatArray): Pair<FloatArray, FloatArray> {
        require(left.size == SEG && right.size == SEG)
        val chans = arrayOf(left, right)
        val re = DoubleArray(N_FFT); val im = DoubleArray(N_FFT)
        for (c in 0..1) for (f in 0 until FRAMES) {
            val x = chans[c]; val o = f * HOP
            for (k in 0 until N_FFT) { re[k] = x[o + k] * WIN[k]; im[k] = 0.0 }
            fft.transform(re, im, inverse = false)
            System.arraycopy(re, 0, sRe[c][f], 0, half); System.arraycopy(im, 0, sIm[c][f], 0, half)
            val base = (c * FRAMES + f) * BINS
            for (b in 0 until BINS) mag[base + b] = sqrt(re[b] * re[b] + im[b] * im[b]).toFloat()
        }
        val v = net.vocals(mag.copyOf()); val a = net.accompaniment(mag.copyOf())
        require(v.size == mag.size && a.size == mag.size) { "مخرج الشبكة بطول غلط" }
        val out = arrayOf(FloatArray(SEG), FloatArray(SEG))
        for (c in 0..1) {
            java.util.Arrays.fill(acc, 0.0)
            for (f in 0 until FRAMES) {
                val base = (c * FRAMES + f) * BINS
                for (b in 0 until N_FFT) { re[b] = 0.0; im[b] = 0.0 }
                for (b in 0 until BINS) {
                    val vv = v[base + b].toDouble(); val aa = a[base + b].toDouble()
                    val m = (vv * vv + 5e-11) / (vv * vv + aa * aa + 1e-10)
                    re[b] = sRe[c][f][b] * m; im[b] = sIm[c][f][b] * m
                }
                // تماثل هرميتي عشان الناتج يبقى حقيقي (الترددات فوق 1024 ماسكها صفر زي sherpa)
                for (b in 1 until N_FFT / 2) { re[N_FFT - b] = re[b]; im[N_FFT - b] = -im[b] }
                fft.transform(re, im, inverse = true)
                val o = f * HOP
                for (k in 0 until N_FFT) acc[o + k] += re[k] * WIN[k]
            }
            val dst = out[c]
            for (t in 0 until SEG) dst[t] = (acc[t] / maxOf(NORM[t], 1e-8)).toFloat()
        }
        return out[0] to out[1]
    }
}
