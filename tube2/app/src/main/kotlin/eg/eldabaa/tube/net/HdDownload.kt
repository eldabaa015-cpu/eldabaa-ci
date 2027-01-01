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
import kotlinx.coroutines.flow.update
import okhttp3.Request
import java.io.File
import java.nio.ByteBuffer

/**
 * تحميل بجودة عالية زي سناب تيوب: يوتيوب بيدي الملف المدموج 360 بس، فبننزّل الصورة (لحد 1080)
 * والصوت لوحدهم ونلزقهم على التليفون (من غير إعادة ضغط، فبيخلص بسرعة ومن غير ما الجودة تقل).
 */
object HdDownload {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    /** نسبة التحميل لكل فيديو (بيكمل حتى لو قفلت المشغّل أو خرجت من التطبيق: خدمة في المقدمة بإشعار). */
    val progress = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Int>>(emptyMap())
    /** حجز ذرّي: ضغطتين على نفس التحميل في نفس اللحظة = شغل واحد بس. */
    private val claimed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** اسم كل تحميل شغال (للعرض في صفحة التحميلات). */
    val names = kotlinx.coroutines.flow.MutableStateFlow<Map<String, String>>(emptyMap())
    /** بيزيد كل ما تحميل يخلص (صفحة التحميلات بتعيد قراية الملفات). */
    val done = kotlinx.coroutines.flow.MutableStateFlow(0)
    /** نتيجة كل شغل خلص (الملف اللي اتحفظ أو سبب الوقوف) لشاشة «شيل الموسيقى من ملف». */
    data class Outcome(val uri: android.net.Uri?, val mime: String, val error: String?)
    val outcomes = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Outcome>>(emptyMap())
    /** من العدد ده بيظهر تحذير، من غير أي حد أقصى مخفي. */
    const val WARN_AT = 150
    private const val FOLDER = "EldabaaTube"

    enum class Kind(val label: String) { VIDEO("فيديو"), AUDIO("صوت بس"), VIDEO_PURE("فيديو من غير موسيقى"), AUDIO_PURE("صوت بس من غير موسيقى") }

    /**
     * pure = الصوت النقي الكامل لو موجود. لو مش موجود، شغل التحميل نفسه بيشيل الموسيقى (النسبة بتتحرك وقت الفصل)،
     * فاختيار «من غير موسيقى» عمره ما يستنى إن الفيديو الحالي يخلص نقي.
     */
    fun enqueue(ctx: Context, url: String, kind: Kind, videoUrl: String?, audioUrl: String?, title: String, height: Int, pure: eg.eldabaa.tube.pure.PureEngine.Track? = null) {
        val key = "$url|${kind.name}|$height"   // نفس الفيديو بجودتين أو نوعين = تحميلين منفصلين
        val label = "$title (${kind.label})"
        launchJob(ctx, key, label) { app, onP ->
            saveKind(app, kind, videoUrl, audioUrl, title, pure, url, onP).also {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(app, "اتحمل (${kind.label}${if (kind == Kind.VIDEO || kind == Kind.VIDEO_PURE) " ${height}p" else ""}) في مجلد التنزيلات", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /**
     * ملف صوت أو فيديو من التليفون (مشاركة أو فتح): بيشيل الموسيقى ويحفظ نفس النوع في التنزيلات
     * (صوت → m4a من غير موسيقى، فيديو → mp4 بنفس الصورة والصوت النقي). بيرجّع مفتاح الشغل.
     */
    fun enqueueFile(ctx: Context, uri: android.net.Uri, mimeHint: String?): String {
        val key = "file|$uri"
        val app = ctx.applicationContext
        val r = app.contentResolver
        val mime = (mimeHint?.takeIf { it.startsWith("audio/") || it.startsWith("video/") } ?: r.getType(uri)).orEmpty()
        val isVideo = mime.startsWith("video/")
        val display = runCatching {
            r.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment ?: "ملف"
        val base = display.substringBeforeLast('.').ifBlank { display }
        launchJob(ctx, key, "$base (من غير موسيقى)") { a, onP ->
            val dir = newJobDir(a)
            try {
                val inF = File(dir, "in.media")
                // ننسخ الملف على طول (إذن القراية ممكن يروح لما الشاشة تتقفل)
                val n = (a.contentResolver.openInputStream(uri) ?: error("الملف مش متاح")).use { s -> inF.outputStream().use { s.copyTo(it) } }
                if (n <= 0L) error("الملف فاضي")
                onP(5)
                val (pcm, frames) = eg.eldabaa.tube.pure.PureEngine.separateToFile(a, inF.path, File(dir, "pure.pcm")) { onP(5 + it * 80 / 100) }
                val aac = File(dir, "a.m4a")
                eg.eldabaa.tube.pure.AacEncoder.encode(pcm, frames, aac); pcm.delete(); onP(92)
                val out = if (isVideo) File(dir, "out.mp4").also { mux(inF, aac, it) } else aac
                val outMime = if (isVideo) "video/mp4" else "audio/mp4"
                val saved = publish(a, out, safeName(base) + " - من غير موسيقى." + if (isVideo) "mp4" else "m4a", outMime)
                outcomes.update { it + (key to Outcome(saved, outMime, null)) }
                "ok"
            } catch (e: Throwable) {
                if (e !is kotlinx.coroutines.CancellationException) outcomes.update { it + (key to Outcome(null, "", "شيل الموسيقى من الملف وقف. جرّب ملف تاني أو شاركه تاني")) }
                throw e
            } finally { dir.deleteRecursively() }
        }
        return key
    }

    /** شغل واحد في الخلفية بنسبته، والخدمة اللي في المقدمة شغالة طول ما فيه شغل (فالتحميل بيكمل لو خرجت من التطبيق). */
    private fun launchJob(ctx: Context, key: String, label: String, body: suspend (Context, (Int) -> Unit) -> String) {
        if (!claimed.add(key)) return
        val app = ctx.applicationContext
        outcomes.update { it - key }
        progress.update { it + (key to 0) }
        names.update { it + (key to label) }
        DownloadService.start(app)
        scope.launch {
            val r = runCatching { body(app) { pc -> progress.update { m -> if (key in m) m + (key to pc.coerceIn(0, 99)) else m } } }
            progress.update { it - key }; names.update { it - key }; claimed.remove(key)
            done.update { it + 1 }
            r.onFailure { e ->
                android.util.Log.e("HdDownload", "فشل", e)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(app, "التحميل وقف: $label. دوس «تحميل» تاني", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    suspend fun saveKind(ctx: Context, kind: Kind, videoUrl: String?, audioUrl: String?, title: String, pure: eg.eldabaa.tube.pure.PureEngine.Track?, key: String? = null, onProgress: (Int) -> Unit): String = withContext(Dispatchers.IO) {
        // مجلد لكل تحميل: تحميلين في نفس الوقت ما يمسحوش ملفات بعض
        val dir = newJobDir(ctx)
        val v = File(dir, "v.part"); val a = File(dir, "a.part"); val out = File(dir, "out.mp4")
        // الصوت النقي: الجاهز لو كامل، وإلا شغل التحميل يشيل الموسيقى بنفسه (من رابط الصوت، أو من ملف الفيديو لو مدموج)
        fun readyPure() = pure?.takeIf { it.complete && it.file.length() == it.frames * 4L }
        suspend fun pureAudio(fallback: File?, from: Int, to: Int): Pair<File, Int> {
            val p = readyPure()
            if (p != null) return p.file to p.frames
            val src = audioUrl ?: fallback?.path ?: error("مفيش صوت للفيديو ده")
            return eg.eldabaa.tube.pure.PureEngine.separateToFile(ctx, src, File(dir, "pure.pcm"), key) { onProgress(from + it * (to - from) / 100) }
        }
        try {
            val name = safeName(title) + (if (kind == Kind.AUDIO_PURE || kind == Kind.VIDEO_PURE) " - من غير موسيقى" else "")
            when (kind) {
                Kind.VIDEO -> { fetch(videoUrl!!, v) { onProgress(it * 85 / 100) }; fetch(audioUrl!!, a) { onProgress(85 + it / 10) }; mux(v, a, out) }
                Kind.AUDIO -> { fetch(audioUrl!!, out) { onProgress(it * 95 / 100) } }
                Kind.VIDEO_PURE -> {
                    fetch(videoUrl!!, v) { onProgress(it * 30 / 100) }
                    val (pcm, frames) = pureAudio(v, 30, 90)
                    eg.eldabaa.tube.pure.AacEncoder.encode(pcm, frames, a); onProgress(95); mux(v, a, out)
                }
                Kind.AUDIO_PURE -> {
                    // مفيش رابط صوت لوحده والنقي مش جاهز: نشيل الموسيقى من الملف المدموج
                    val fb = if (audioUrl == null && readyPure() == null && videoUrl != null) File(dir, "v.media").also { f -> fetch(videoUrl, f) { onProgress(it * 10 / 100) } } else null
                    val (pcm, frames) = pureAudio(fb, 10, 85)
                    // صوت من غير موسيقى ومن غير سكتات طويلة (أقصى 0.2 ث، ومزج 10 مللي عند كل وصلة)
                    val tight = File(dir, "tight.pcm"); val n = eg.eldabaa.tube.pure.SilenceCompact.compact(pcm, frames, tight); onProgress(90)
                    eg.eldabaa.tube.pure.AacEncoder.encode(tight, n, out); onProgress(97)
                }
            }
            val audioOnly = kind == Kind.AUDIO || kind == Kind.AUDIO_PURE
            val file = "$name.${if (audioOnly) "m4a" else "mp4"}"
            publish(ctx, out, file, if (audioOnly) "audio/mp4" else "video/mp4")
            onProgress(100); file
        } finally { dir.deleteRecursively() }
    }

    /** ملف خلص في التنزيلات/EldabaaTube. */
    data class DoneFile(val uri: android.net.Uri, val name: String, val mime: String, val size: Long)

    /** الملفات اللي اتحملت (من التنزيلات بالمسار)، الأحدث الأول. */
    fun finished(ctx: Context): List<DoneFile> {
        val base = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val cols = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.MIME_TYPE, MediaStore.Downloads.SIZE)
        val list = ArrayList<DoneFile>()
        runCatching {
            ctx.contentResolver.query(base, cols, "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?", arrayOf(Environment.DIRECTORY_DOWNLOADS + "/$FOLDER/%"),
                "${MediaStore.Downloads.DATE_ADDED} DESC")?.use { c ->
                while (c.moveToNext()) list.add(DoneFile(android.content.ContentUris.withAppendedId(base, c.getLong(0)), c.getString(1).orEmpty(), c.getString(2) ?: "*/*", c.getLong(3)))
            }
        }.onFailure { android.util.Log.w("HdDownload", "قراية التنزيلات", it) }
        return list
    }

    fun safeName(title: String) = title.replace(Regex("""[\\/:*?"<>|]"""), " ").take(80).trim().ifEmpty { "فيديو" }

    /** بيلزق صورة من ملف وصوت من ملف في mp4 واحد. */
    fun mux(video: File, audio: File, out: File) {
        val mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        // نختار التراك بنوعه (صورة/صوت) مش أول تراك وخلاص
        val idx = IntArray(2)
        val exs = listOf(video to "video/", audio to "audio/").mapIndexed { k, (f, kind) -> MediaExtractor().apply {
            setDataSource(f.path)
            val t = (0 until trackCount).firstOrNull { getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME).orEmpty().startsWith(kind) }
                ?: error("الملف مفيهوش ${if (kind == "video/") "صورة" else "صوت"}")
            selectTrack(t); idx[k] = t } }
        try {
            val tracks = exs.mapIndexed { k, ex -> mux.addTrack(ex.getTrackFormat(idx[k])) }
            // فيديو متصور بالموبايل بالطول: نحافظ على اتجاهه
            exs[0].getTrackFormat(idx[0]).let { f -> if (f.containsKey(android.media.MediaFormat.KEY_ROTATION)) mux.setOrientationHint(f.getInteger(android.media.MediaFormat.KEY_ROTATION)) }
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

    /** تحميل على أجزاء، وكل جزء لازم يبدأ من مكانه بالظبط، والملف لازم يكمل بحجمه الكامل، وإلا يفشل (مفيش ملف ناقص يتحفظ). */
    internal fun fetch(url: String, f: File, progress: (Int) -> Unit) {
        val client = OkDownloader.instance.client
        val chunk = 8L * 1024 * 1024
        var pos = 0L; var total = -1L
        f.outputStream().use { os ->
            while (total < 0 || pos < total) {
                val req = Request.Builder().url(url).header("User-Agent", OkDownloader.USER_AGENT)
                    .header("Range", "bytes=$pos-${pos + chunk - 1}").build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body ?: error("مفيش بيانات")
                    when (resp.code) {
                        200 -> {
                            if (pos != 0L) error("السيرفر رجّع الملف من الأول في نص التحميل")
                            val len = body.contentLength()
                            val n = body.byteStream().copyTo(os)
                            if (len >= 0 && n != len) error("الملف وصل ناقص ($n من $len)")
                            if (n <= 0L) error("رد فاضي (0 بايت)")
                            pos = n; total = n
                        }
                        206 -> {
                            val cr = resp.header("Content-Range") ?: error("رد جزئي من غير حدود")
                            val m = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""").find(cr) ?: error("حدود الجزء غلط: $cr")
                            if (m.groupValues[1].toLong() != pos) error("الجزء بدأ من مكان غلط")
                            total = m.groupValues[3].toLongOrNull() ?: error("حجم الملف مش معروف")
                            val want = m.groupValues[2].toLong() - pos + 1
                            val n = body.byteStream().copyTo(os)
                            if (n != want) error("جزء ناقص ($n من $want)")
                            pos += n
                        }
                        else -> error("التحميل رجع ${resp.code}")
                    }
                    if (total > 0) progress((pos * 100 / total).toInt())
                }
            }
        }
        if (f.length() != total) error("حجم الملف ${f.length()} مش مطابق $total")
    }

    private fun newJobDir(c: Context): File =
        File(c.cacheDir, "dl/" + java.util.UUID.randomUUID()).also { check(it.mkdirs() || it.isDirectory) { "مش قادر أعمل فولدر التحميل" } }

    internal fun publish(ctx: Context, src: File, name: String, mime: String): android.net.Uri {
        if (!src.isFile || src.length() <= 0L) error("ملف التحميل فاضي (0 بايت)")
        val cv = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/$FOLDER")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: error("التنزيلات مش متاحة")
        return try {
            val n = r.openOutputStream(uri)!!.use { os -> src.inputStream().use { it.copyTo(os) } }
            if (n != src.length()) error("الحفظ في التنزيلات ناقص")
            cv.clear(); cv.put(MediaStore.Downloads.IS_PENDING, 0)
            if (r.update(uri, cv, null, null) != 1) error("الملف ما اتنشرش في التنزيلات")
            uri
        } catch (e: Throwable) { runCatching { r.delete(uri, null, null) }; throw e }
    }
}
