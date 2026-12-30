package eg.eldabaa.tube.core.pure

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.test.Test

/**
 * جودة شيل الموسيقى على أغاني حقيقية (MUSDB18، صوت مغني + موسيقى حقيقية) مش خليط صناعي.
 * بنقيس SDR للصوت الناتج قصاد صوت المغني الأصلي، وبنقارنه بالخليط نفسه (من غير شيل).
 * بيشتغل لو -Dmusdb.dir و -Dspleeter.dir موجودين (على CI).
 */
class RealSongsTest {
    private fun wav(f: File): Pair<FloatArray, FloatArray> {
        val b = f.readBytes(); var off = 12; var dataOff = -1; var dataLen = 0
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        while (off + 8 <= b.size) {
            val id = String(b, off, 4); val len = bb.getInt(off + 4)
            if (id == "data") { dataOff = off + 8; dataLen = minOf(len, b.size - off - 8); break }
            off += 8 + len + (len and 1)
        }
        require(dataOff > 0) { "wav من غير data" }
        val n = dataLen / 4; val l = FloatArray(n); val r = FloatArray(n)
        val d = ByteBuffer.wrap(b, dataOff, dataLen).order(ByteOrder.LITTLE_ENDIAN)
        for (k in 0 until n) { l[k] = d.short / 32768f; r[k] = d.short / 32768f }
        return l to r
    }
    private fun sdr(ref: FloatArray, est: FloatArray): Double {
        var s = 0.0; var e = 0.0; val n = minOf(ref.size, est.size)
        for (k in 0 until n) { val x = ref[k].toDouble(); val d = x - est[k]; s += x * x; e += d * d }
        return if (s < 1e-9) Double.NaN else 10 * log10((s + 1e-12) / (e + 1e-12))
    }

    @Test fun musdbVocals() {
        val m = System.getProperty("musdb.dir")?.let(::File); val sp = System.getProperty("spleeter.dir")?.let(::File)
        if (m == null || sp == null || !m.isDirectory) { println("RESULT أغاني حقيقية: اتخطّى (مفيش MUSDB)"); return }
        val dirs = m.listFiles()!!.filter { File(it, "mix.wav").exists() }.sortedBy { it.name }
        val gains = ArrayList<Double>(); val outs = ArrayList<Double>(); var silent = 0
        val t0 = System.nanoTime()
        SpleeterOnnxTest.OrtNet(sp, Runtime.getRuntime().availableProcessors()).use { net ->
            val s = Spleeter(net)
            for (d in dirs) {
                val (ml, mr) = wav(File(d, "mix.wav")); val (vl, vr) = wav(File(d, "vocals.wav"))
                val total = ml.size; val plan = SegmentPlan(total)
                val ol = FloatArray(total); val or = FloatArray(total)
                val asm = Assembler(plan) { st, a, b -> System.arraycopy(a, 0, ol, st, a.size); System.arraycopy(b, 0, or, st, b.size) }
                for (i in 0 until plan.count) {
                    val il = FloatArray(plan.seg) { j -> val t = plan.inputStart(i) + j; if (t in 0 until total) ml[t] else 0f }
                    val ir = FloatArray(plan.seg) { j -> val t = plan.inputStart(i) + j; if (t in 0 until total) mr[t] else 0f }
                    val (a, b) = s.separate(il, ir); asm.accept(i, a, b)
                }
                val before = (sdr(vl, ml) + sdr(vr, mr)) / 2; val after = (sdr(vl, ol) + sdr(vr, or)) / 2
                if (before.isNaN() || after.isNaN()) { silent++; continue }
                outs.add(after); gains.add(after - before)
            }
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        fun med(x: List<Double>) = x.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }
        val better = gains.count { it > 0 }
        println("RESULT أغاني حقيقية MUSDB (${outs.size} أغنية، $silent من غير غنا اتشالوا): SDR الصوت بعد الشيل وسيط ${"%.2f".format(med(outs))} dB، التحسن وسيط ${"%.2f".format(med(gains))} dB، اتحسنت $better/${gains.size}، الوقت ${ms} ms")
    }
}
