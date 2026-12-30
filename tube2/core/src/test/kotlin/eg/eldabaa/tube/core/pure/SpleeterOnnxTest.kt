package eg.eldabaa.tube.core.pure

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*
import kotlin.test.Test
import kotlin.test.assertTrue

/** الموديل الحقيقي على 4 دقايق كلام + موسيقى: الوقت ونضافة الصوت. بيشتغل لو -Dspleeter.dir موجود (على CI). */
class SpleeterOnnxTest {
    class OrtNet(dir: File, threads: Int) : MaskNet, AutoCloseable {
        private val env = OrtEnvironment.getEnvironment()
        private val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(threads) }
        private val v = env.createSession(File(dir, "vocals.fp16.onnx").path, opts)
        private val a = env.createSession(File(dir, "accompaniment.fp16.onnx").path, opts)
        private fun run(s: OrtSession, x: FloatArray): FloatArray =
            OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(2, 1, 512, 1024)).use { t ->
                s.run(mapOf("x" to t)).use { res -> val o = res[0] as OnnxTensor; val fb = o.floatBuffer; FloatArray(fb.remaining()).also { fb.get(it) } }
            }
        override fun vocals(x: FloatArray) = run(v, x)
        override fun accompaniment(x: FloatArray) = run(a, x)
        override fun close() { v.close(); a.close() }
    }

    @Test fun fourMinutes() {
        val dir = System.getProperty("spleeter.dir")?.let(::File)
        if (dir == null || !File(dir, "vocals.fp16.onnx").exists()) { println("RESULT الموديل الحقيقي: اتخطّى (مفيش موديل)"); return }
        val sr = 44100; val total = 240 * sr
        val speech = Fixture.speech(total)
        val music = Fixture.music(total)
        val mixL = FloatArray(total) { speech[it] + music[it] }; val mixR = mixL.copyOf()
        val outL = FloatArray(total); val outR = FloatArray(total)
        val plan = SegmentPlan(total)
        var firstMs = -1L
        val t0 = System.nanoTime()
        OrtNet(dir, Runtime.getRuntime().availableProcessors()).use { net ->
            val sp = Spleeter(net)
            val asm = Assembler(plan) { s, l, r -> System.arraycopy(l, 0, outL, s, l.size); System.arraycopy(r, 0, outR, s, r.size) }
            val done = BooleanArray(plan.count)
            while (true) {
                val i = plan.next(0, done) ?: break
                val il = FloatArray(plan.seg) { j -> val t = plan.inputStart(i) + j; if (t in 0 until total) mixL[t] else 0f }
                val (vl, vr) = sp.separate(il, il.copyOf())
                asm.accept(i, vl, vr); done[i] = true
                if (firstMs < 0) firstMs = (System.nanoTime() - t0) / 1_000_000
            }
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        fun sdr(ref: FloatArray, est: FloatArray): Double { var s = 0.0; var e = 0.0; for (k in ref.indices) { s += ref[k].toDouble().pow(2); e += (ref[k] - est[k]).toDouble().pow(2) }; return 10 * log10(s / e) }
        val before = sdr(speech, mixL); val after = sdr(speech, outL)
        println("RESULT شيل الموسيقى (4 دقايق، ${plan.count} جزء، ${Runtime.getRuntime().availableProcessors()} أنوية): أول جزء جاهز ${firstMs} ms، الكل ${ms} ms، نضافة الكلام ${"%.1f".format(before)} → ${"%.1f".format(after)} dB")
        assertTrue(after - before >= 6.0, "التحسن أقل من 6 dB")
    }
}

/** صوت التجربة: كلام (16 ثانية بتتكرر) + موسيقى صناعية (أكورد + باص + هاي هات). */
object Fixture {
    fun speech(total: Int, sr: Int = 44100): FloatArray {
        val bytes = SpleeterOnnxTest::class.java.getResourceAsStream("/speech16k.wav")!!.readBytes()
        val bb = ByteBuffer.wrap(bytes, 44, bytes.size - 44).order(ByteOrder.LITTLE_ENDIAN)
        val s16 = FloatArray((bytes.size - 44) / 2) { bb.short / 32768f }
        val one = Resampler.resample(s16, 16000, sr)
        return FloatArray(total) { one[it % one.size] }
    }
    fun music(total: Int, sr: Int = 44100): FloatArray {
        var seed = 12345L
        fun noise(): Double { seed = seed * 6364136223846793005L + 1442695040888963407L; return ((seed ushr 33).toDouble() / (1L shl 31)) - 1.0 }
        var hp = 0.0; var prev = 0.0
        return FloatArray(total) { n ->
            val t = n.toDouble() / sr
            val chord = 0.10 * (sin(2 * PI * 220 * t) + 0.5 * sin(2 * PI * 277.18 * t) + 0.5 * sin(2 * PI * 329.63 * t)) * (0.6 + 0.4 * sin(2 * PI * 2 * t))
            val bass = 0.08 * sin(2 * PI * (110 + 55 * floor(t % 4)) * t)
            val x = noise(); hp = 0.7 * (hp + x - prev); prev = x
            val hat = if (t % 0.5 < 0.05) 0.15 * hp else 0.0
            (chord + bass + hat).toFloat()
        }
    }
}
