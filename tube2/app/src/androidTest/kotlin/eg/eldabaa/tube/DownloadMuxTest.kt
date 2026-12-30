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

    /** تحميل من غير موسيقى: الصوت النقي (PCM) بيتحول AAC ويتلزق على الفيديو. */
    @Test fun pureAudioToAacAndVideoWithoutMusic() {
        val rate = 44100; val frames = 3 * rate
        val pcm = File(ctx.cacheDir, "pure-test.pcm")
        val bb = java.nio.ByteBuffer.allocate(frames * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (k in 0 until frames) { val s = (kotlin.math.sin(2 * Math.PI * 300 * k / rate) * 9000).toInt().toShort(); bb.putShort(s).putShort(s) }
        pcm.writeBytes(bb.array())
        val m4a = File(ctx.cacheDir, "pure-test.m4a")
        val t0 = System.nanoTime(); eg.eldabaa.tube.pure.AacEncoder.encode(pcm, frames, m4a); val encMs = (System.nanoTime() - t0) / 1_000_000
        val dA = MediaMetadataRetriever().run { setDataSource(m4a.path); val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong(); release(); d }
        assertTrue("مدة الصوت النقي غلط ($dA ms)", dA in 2800..3300)
        val out = File(ctx.cacheDir, "video-no-music.mp4")
        HdDownload.mux(asset("video-only.mp4"), m4a, out)
        val ex = MediaExtractor(); ex.setDataSource(out.path)
        val mimes = (0 until ex.trackCount).map { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!! }; ex.release()
        assertTrue("الفيديو من غير موسيقى ناقص: $mimes", mimes.any { it.startsWith("video/") } && mimes.contains("audio/mp4a-latm"))
        Log.i("TUBE_RESULT", "download without music: pure pcm -> aac ${m4a.length()} bytes in ${encMs} ms, duration ${dA} ms, muxed tracks=$mimes")
    }
}
