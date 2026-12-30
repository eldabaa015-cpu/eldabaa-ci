package eg.eldabaa.tube.net

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.nio.ByteBuffer

/**
 * تحميل بجودة عالية زي سناب تيوب: يوتيوب بيدي الملف المدموج 360 بس، فبننزّل الصورة (لحد 1080)
 * والصوت لوحدهم ونلزقهم على التليفون (من غير إعادة ضغط، فبيخلص بسرعة ومن غير ما الجودة تقل).
 */
object HdDownload {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    /** نسبة التحميل لكل فيديو (بيكمل حتى لو قفلت المشغّل). */
    val progress = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Int>>(emptyMap())

    fun enqueue(ctx: Context, key: String, videoUrl: String, audioUrl: String, title: String, height: Int) {
        if (key in progress.value) return
        val app = ctx.applicationContext
        progress.value = progress.value + (key to 0)
        scope.launch {
            val r = runCatching { save(app, videoUrl, audioUrl, title) { pc -> progress.value = progress.value + (key to pc) } }
            progress.value = progress.value - key
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                r.onSuccess { android.widget.Toast.makeText(app, "اتحمل ${height}p: هتلاقيه في التنزيلات/EldabaaTube", android.widget.Toast.LENGTH_LONG).show() }
                    .onFailure { android.util.Log.e("HdDownload", "فشل", it); android.widget.Toast.makeText(app, "التحميل وقف. دوس «تحميل» تاني", android.widget.Toast.LENGTH_LONG).show() }
            }
        }
    }

    /** بيرجّع اسم الملف اللي اتحفظ في التنزيلات. */
    suspend fun save(ctx: Context, videoUrl: String, audioUrl: String, title: String, onProgress: (Int) -> Unit = {}): String = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "dl").apply { mkdirs() }
        val v = File(dir, "v.part"); val a = File(dir, "a.part"); val out = File(dir, "out.mp4")
        try {
            fetch(videoUrl, v) { onProgress(it * 85 / 100) }
            fetch(audioUrl, a) { onProgress(85 + it * 10 / 100) }
            mux(v, a, out)
            onProgress(97)
            val name = safeName(title) + ".mp4"
            publish(ctx, out, name)
            onProgress(100)
            name
        } finally { v.delete(); a.delete(); out.delete() }
    }

    fun safeName(title: String) = title.replace(Regex("""[\\/:*?"<>|]"""), " ").take(80).trim().ifEmpty { "فيديو" }

    /** بيلزق صورة من ملف وصوت من ملف في mp4 واحد. */
    fun mux(video: File, audio: File, out: File) {
        val mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val exs = listOf(video, audio).map { f -> MediaExtractor().apply { setDataSource(f.path); selectTrack(0) } }
        try {
            val tracks = exs.map { mux.addTrack(it.getTrackFormat(0)) }
            mux.start()
            val buf = ByteBuffer.allocate(4 shl 20); val info = MediaCodec.BufferInfo()
            for ((i, ex) in exs.withIndex()) {
                while (true) {
                    val n = ex.readSampleData(buf, 0); if (n < 0) break
                    val key = ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                    info.set(0, n, ex.sampleTime, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    mux.writeSampleData(tracks[i], buf, info)
                    ex.advance()
                }
            }
            mux.stop()
        } finally { exs.forEach { it.release() }; runCatching { mux.release() } }
    }

    private fun fetch(url: String, f: File, progress: (Int) -> Unit) {
        val client = OkDownloader.instance.client
        val chunk = 8L * 1024 * 1024
        f.outputStream().use { os ->
            var pos = 0L; var total = -1L
            while (total < 0 || pos < total) {
                val req = Request.Builder().url(url).header("User-Agent", OkDownloader.USER_AGENT)
                    .header("Range", "bytes=$pos-${pos + chunk - 1}").build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code !in listOf(200, 206)) error("التحميل رجع ${resp.code}")
                    val body = resp.body ?: error("مفيش بيانات")
                    if (resp.code == 200) { body.byteStream().copyTo(os); progress(100); return }
                    total = resp.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: -1L
                    val n = body.byteStream().copyTo(os)
                    if (n == 0L || total < 0) { progress(100); return }
                    pos += n
                    progress((pos * 100 / total).toInt())
                }
            }
        }
    }

    private fun publish(ctx: Context, src: File, name: String) {
        val cv = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/EldabaaTube")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: error("التنزيلات مش متاحة")
        r.openOutputStream(uri)!!.use { os -> src.inputStream().use { it.copyTo(os) } }
        cv.clear(); cv.put(MediaStore.Downloads.IS_PENDING, 0); r.update(uri, cv, null, null)
    }
}
