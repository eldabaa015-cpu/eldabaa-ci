package eg.eldabaa.tube

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eg.eldabaa.tube.player.PlaybackService
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import androidx.test.rule.GrantPermissionRule
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** تجربة حقيقية على التليفون الافتراضي: الخدمة بتشغّل فورًا وبتكمل في الخلفية. */
@RunWith(AndroidJUnit4::class)
class PlaybackTest {
    @get:Rule(order = 0) val notif: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val inst = InstrumentationRegistry.getInstrumentation()

    private fun wav(seconds: Int): File {
        val rate = 22050; val n = rate * seconds
        val f = File(ctx.cacheDir, "test-$seconds.wav")
        val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(n * 2)
        for (i in 0 until n) b.putShort((sin(2 * PI * 440 * i / rate) * 8000).toInt().toShort())
        f.writeBytes(b.array()); return f
    }

    private fun connect(): MediaController {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        var c: MediaController? = null
        inst.runOnMainSync { }
        val f = MediaController.Builder(ctx, token).buildAsync()
        c = f.get(10, java.util.concurrent.TimeUnit.SECONDS)
        return c!!
    }

    private fun <T> main(block: () -> T): T {
        val box = arrayOfNulls<Any>(1)
        inst.runOnMainSync { box[0] = block() }
        @Suppress("UNCHECKED_CAST")
        val r = box[0] as T
        return r
    }

    @Test fun startsWithin4sAndKeepsPlaying_20runs() {
        val file = wav(30)
        val c = connect()
        val times = ArrayList<Long>()
        repeat(20) { run ->
            val t0 = System.currentTimeMillis()
            main {
                c.setMediaItem(MediaItem.Builder().setMediaId("t$run").setRequestMetadata(
                    MediaItem.RequestMetadata.Builder().setMediaUri(Uri.fromFile(file)).build()).build())
                c.prepare(); c.play()
            }
            while (!main { c.isPlaying } && System.currentTimeMillis() - t0 < 10_000) Thread.sleep(50)
            val took = System.currentTimeMillis() - t0
            times.add(took)
            assertTrue("المرة $run ما اشتغلتش خلال 4 ث ($took ms)", took <= 4000)
            Thread.sleep(1500)
            val pos = main { c.currentPosition }
            assertTrue("التشغيل ما اتحركش في المرة $run (pos=$pos)", pos >= 1000)
        }
        android.util.Log.i("TUBE_RESULT", "start times ms: ${times.sorted()}  max=${times.max()}")
        main { c.stop(); c.release() }
    }

    @Test fun keepsPlayingWithNoUiController() {
        val file = wav(20)
        val c = connect()
        main { c.setMediaItem(MediaItem.Builder().setMediaId("bg").setRequestMetadata(
            MediaItem.RequestMetadata.Builder().setMediaUri(Uri.fromFile(file)).build()).build()); c.prepare(); c.play() }
        Thread.sleep(2000)
        val before = main { c.currentPosition }
        main { c.release() }        // الواجهة اتقفلت
        Thread.sleep(4000)
        val c2 = connect()
        val after = main { c2.currentPosition }
        val playing = main { c2.isPlaying }
        android.util.Log.i("TUBE_RESULT", "background: before=$before after=$after playing=$playing")
        assertTrue("الصوت وقف لما الواجهة اتقفلت ($before → $after)", playing && after >= before + 3000)
        main { c2.stop(); c2.release() }
    }

    @Test fun playbackStateNeverIdleAfterPrepare() {
        val file = wav(5)
        val c = connect()
        main { c.setMediaItem(MediaItem.Builder().setMediaId("x").setRequestMetadata(
            MediaItem.RequestMetadata.Builder().setMediaUri(Uri.fromFile(file)).build()).build()); c.prepare(); c.play() }
        Thread.sleep(1500)
        assertTrue(main { c.playbackState } != Player.STATE_IDLE)
        main { c.stop(); c.release() }
    }
}
