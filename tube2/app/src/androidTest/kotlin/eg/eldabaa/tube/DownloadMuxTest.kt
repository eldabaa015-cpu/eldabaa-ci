package eg.eldabaa.tube

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eg.eldabaa.tube.net.HdDownload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** التحميل بجودة عالية: صورة لوحدها + صوت لوحده (زي يوتيوب بالظبط، fMP4) بيتلزقوا في mp4 واحد شغال. */
@RunWith(AndroidJUnit4::class)
class DownloadMuxTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val inst = InstrumentationRegistry.getInstrumentation()

    private fun asset(name: String) = File(ctx.cacheDir, name).also { f -> inst.context.assets.open(name).use { i -> f.outputStream().use { i.copyTo(it) } } }

    @Test fun videoPlusAudioBecomesOnePlayableMp4_20times() {
        val v = asset("video-only.mp4"); val a = asset("audio-only.m4a")
        val times = ArrayList<Long>()
        repeat(20) { run ->
            val out = File(ctx.cacheDir, "muxed-$run.mp4")
            val t0 = System.nanoTime(); HdDownload.mux(v, a, out); times.add((System.nanoTime() - t0) / 1_000_000)
            val ex = MediaExtractor(); ex.setDataSource(out.path)
            val mimes = (0 until ex.trackCount).map { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!! }
            ex.release()
            assertEquals("عدد المسارات في المرة $run", 2, mimes.size)
            assertTrue("مفيش صورة: $mimes", mimes.any { it.startsWith("video/") })
            assertTrue("مفيش صوت: $mimes", mimes.any { it.startsWith("audio/") })
            val dur = MediaMetadataRetriever().run { setDataSource(out.path); val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong(); release(); d }
            assertTrue("المدة غلط ($dur ms)", dur in 2800..3300)
            out.delete()
        }
        Log.i("TUBE_RESULT", "hd download mux: 20/20 ok (video+audio tracks, 3 s), times ms max=${times.max()}")
    }
}
