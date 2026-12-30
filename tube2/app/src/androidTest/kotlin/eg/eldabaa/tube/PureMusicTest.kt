package eg.eldabaa.tube

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import eg.eldabaa.tube.core.pure.Resampler
import eg.eldabaa.tube.player.PlaybackService
import eg.eldabaa.tube.pure.PureEngine
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * شيل الموسيقى على التليفون الافتراضي: 4 دقايق كلام + موسيقى.
 * بنقيس: أول جزء نقي جاهز بعد قد إيه، الكل بعد قد إيه، نضافة الكلام، والكاش بالبصمة،
 * وإن المشغّل بيبدأ فورًا ومايقفش وبيبدّل للنقي لوحده.
 */
@RunWith(AndroidJUnit4::class)
class PureMusicTest {
    @get:Rule val notif: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val sr = 44100

    private fun speech(total: Int): FloatArray {
        val bytes = inst.context.assets.open("speech16k.wav").readBytes()
        val bb = ByteBuffer.wrap(bytes, 44, bytes.size - 44).order(ByteOrder.LITTLE_ENDIAN)
        val s16 = FloatArray((bytes.size - 44) / 2) { bb.short / 32768f }
        val one = Resampler.resample(s16, 16000, sr)
        return FloatArray(total) { one[it % one.size] }
    }

    private fun music(total: Int, seed0: Long = 12345L): FloatArray {
        var seed = seed0; var hp = 0.0; var prev = 0.0
        fun noise(): Double { seed = seed * 6364136223846793005L + 1442695040888963407L; return ((seed ushr 33).toDouble() / (1L shl 31)) - 1.0 }
        return FloatArray(total) { n ->
            val t = n.toDouble() / sr
            val chord = 0.10 * (sin(2 * PI * 220 * t) + 0.5 * sin(2 * PI * 277.18 * t) + 0.5 * sin(2 * PI * 329.63 * t)) * (0.6 + 0.4 * sin(2 * PI * 2 * t))
            val bass = 0.08 * sin(2 * PI * (110 + 55 * floor(t % 4)) * t)
            val x = noise(); hp = 0.7 * (hp + x - prev); prev = x
            (chord + bass + (if (t % 0.5 < 0.05) 0.15 * hp else 0.0)).toFloat()
        }
    }

    /** بيكتب كلام + موسيقى في wav ستيريو وهو ماشي (من غير ما يشيل الملف كله في الذاكرة)، وبيرجّع نضافة الكلام قبل الشيل. */
    private fun writeMix(f: File, sp: FloatArray, musicSeed: Long): Double {
        val n = sp.size; val mu = music(n, musicSeed)
        var s = 0.0; var e = 0.0
        f.outputStream().buffered(1 shl 16).use { os ->
            val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2)
                .putInt(sr).putInt(sr * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(n * 4)
            os.write(h.array())
            val b = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            for (k in 0 until n) {
                val x = sp[k] + mu[k]; s += sp[k].toDouble().pow(2); e += mu[k].toDouble().pow(2)
                val v = (x.coerceIn(-1f, 1f) * 32767).toInt().toShort()
                b.clear(); b.putShort(v).putShort(v); os.write(b.array())
            }
        }
        return 10 * log10(s / e)
    }

    private fun <T> main(block: () -> T): T { val box = arrayOfNulls<Any>(1); inst.runOnMainSync { box[0] = block() }; @Suppress("UNCHECKED_CAST") return box[0] as T }

    private fun freshCache() { File(ctx.cacheDir, "pure").deleteRecursively() }

    @Test fun fourMinutes_timeQualityAndHashCache() {
        freshCache()
        val total = 240 * sr
        val sp = speech(total)
        val f = File(ctx.cacheDir, "mix-240.wav"); val before = writeMix(f, sp, 12345L)
        main { PureEngine.init(ctx); PureEngine.setEnabled(true); PureEngine.setCurrent("test:240", f.path) }
        val t0 = System.currentTimeMillis()
        while (PureEngine.doneMs < 0 && System.currentTimeMillis() - t0 < 900_000) {
            PureEngine.status.value.error?.let { throw AssertionError("شيل الموسيقى وقف: $it") }
            Thread.sleep(200)
        }
        val first = PureEngine.firstReadyMs; val all = PureEngine.doneMs
        assertTrue("ما خلصش", all > 0)
        val t = PureEngine.track!!
        val buf = ShortArray(2 * 65536)
        var p = 0; var ss = 0.0; var ee = 0.0
        while (p < total) {
            val n = minOf(65536, total - p); t.read(p.toLong(), n, buf)
            for (k in 0 until n) { val r = sp[p + k].toDouble(); val d = r - buf[2 * k] / 32768.0; ss += r * r; ee += d * d }
            p += n
        }
        val after = 10 * log10(ss / ee)
        // نفس الفيديو تاني: لازم يبقى جاهز من الكاش على طول (بالبصمة)
        main { PureEngine.setCurrent(null, null); PureEngine.setCurrent("test:240", f.path) }
        val t1 = System.currentTimeMillis()
        while (PureEngine.doneMs < 0 && System.currentTimeMillis() - t1 < 30_000) Thread.sleep(20)
        val cached = PureEngine.doneMs
        Log.i("TUBE_RESULT", "pure 4min: first segment ${first} ms, all ${all} ms, speech SDR ${"%.1f".format(before)} -> ${"%.1f".format(after)} dB, cached reopen ${cached} ms, cores=${Runtime.getRuntime().availableProcessors()}")
        assertTrue("الكلام ما اتنضفش كفاية (${before} → ${after})", after - before >= 6.0)
        assertTrue("الكاش ما اشتغلش ($cached ms)", cached in 0..2000)
        main { PureEngine.setCurrent(null, null); PureEngine.setEnabled(false) }
    }

    @Test fun playerStartsAtOnceNeverStallsAndSwitchesToPure() {
        freshCache()
        val total = 90 * sr
        val f = File(ctx.cacheDir, "mix-90.wav"); writeMix(f, speech(total), 999L)
        main { PureEngine.init(ctx); PureEngine.setEnabled(true) }
        PureEngine.pureFrames.set(0)
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val c: MediaController = MediaController.Builder(ctx, token).buildAsync().get(10, java.util.concurrent.TimeUnit.SECONDS)
        val t0 = System.currentTimeMillis()
        main {
            c.setMediaItem(MediaItem.Builder().setMediaId("pure-test").setRequestMetadata(
                MediaItem.RequestMetadata.Builder().setMediaUri(Uri.fromFile(f)).build()).build())
            c.prepare(); c.play()
        }
        while (!main { c.isPlaying } && System.currentTimeMillis() - t0 < 10_000) Thread.sleep(20)
        val started = System.currentTimeMillis() - t0
        assertTrue("المشغّل استنى النقي ($started ms)", started <= 4000)
        var last = main { c.currentPosition }; var stalls = 0; var pureAt = -1L
        repeat(40) {
            Thread.sleep(500)
            val pos = main { c.currentPosition }
            if (pos - last < 300) stalls++
            last = pos
            if (pureAt < 0 && PureEngine.pureFrames.get() > 0) pureAt = System.currentTimeMillis() - t0
        }
        val pureFrames = PureEngine.pureFrames.get()
        Log.i("TUBE_RESULT", "pure in player: started ${started} ms, pure audio playing after ${pureAt} ms, stalls=$stalls/40, pure frames=$pureFrames, position=${last} ms")
        main { c.stop(); c.release(); PureEngine.setCurrent(null, null); PureEngine.setEnabled(false) }
        assertTrue("التشغيل وقف $stalls مرة", stalls == 0)
        assertTrue("المشغّل ما بدّلش للصوت النقي", pureFrames > 0)
    }
}
