package eg.eldabaa.tube.pure

import android.content.Context
import android.util.Log
import eg.eldabaa.tube.core.pure.Assembler
import eg.eldabaa.tube.core.pure.MuteGuard
import eg.eldabaa.tube.core.pure.Resampler
import eg.eldabaa.tube.core.pure.SegmentPlan
import eg.eldabaa.tube.core.pure.Spleeter
import eg.eldabaa.tube.net.OkDownloader
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/**
 * شيل الموسيقى جوه التليفون (قاعدة 18: التشغيل عمره ما يستنى):
 * الفيديو بيشتغل فورًا بصوته، وفي الخلفية بنفك الصوت ونشيل الموسيقى جزء جزء (12 ثانية)
 * بادئين من مكان التشغيل. كل جزء يخلص، المشغّل بيبدّل له لوحده بمزج ناعم.
 * الناتج بيتحفظ بالبصمة (sha256) فلو اتفتح تاني بيبقى جاهز على طول.
 */
object PureEngine {
    private const val TAG = "PureEngine"
    private const val CACHE_LIMIT = 1_500L * 1024 * 1024

    data class Status(val on: Boolean = false, val working: Boolean = false, val percent: Int = 0, val error: String? = null)

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status

    @Volatile var enabled = false; private set
    @Volatile var track: Track? = null; private set
    /** مكان التشغيل بعينات 44100 (المشغّل بيحدّثه). */
    @Volatile var playhead44 = 0
    // أرقام للقياس والتجارب
    @Volatile var firstReadyMs = -1L; private set
    @Volatile var doneMs = -1L; private set
    val pureFrames = AtomicLong()
    /** عدد أنصاص الثواني اللي كانت هتتكتم ورجعت للأصلي (للقياس). */
    @Volatile var mutedWindows = 0

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var candidate: Pair<String, String>? = null
    private var activeKey: String? = null

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        enabled = prefs().getBoolean("pure_on", false)
        _status.value = Status(on = enabled)
    }

    private fun prefs() = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun dir() = File(app.cacheDir, "pure").apply { mkdirs() }

    /** المفتاح محفوظ: لو قفلت التطبيق وفتحته يفضل زي ما سبته. */
    @Synchronized fun setEnabled(on: Boolean) {
        enabled = on
        prefs().edit().putBoolean("pure_on", on).apply()
        _status.value = _status.value.copy(on = on)
        if (on) candidate?.let { start(it.first, it.second) } else { job?.cancel(); job = null; activeKey = null; _status.value = Status(on = false) }
    }

    /** المشغّل بيبلّغ بالفيديو الحالي: key ثابت للفيديو، source = رابط الصوت أو مسار ملف. */
    @Synchronized fun setCurrent(key: String?, source: String?) {
        candidate = if (key != null && source != null) key to source else null
        if (key != activeKey) { job?.cancel(); job = null; activeKey = null; retire(track); track = null; firstReadyMs = -1; doneMs = -1 }
        if (enabled && candidate != null) start(key!!, source!!)
        else if (candidate == null) _status.value = Status(on = enabled)
    }

    /** الملف القديم بيتقفل بعد ثانيتين (لو المشغّل لسه بيقرا منه آخر حتة) عشان مايفضلش مفتوح. */
    /** الصوت النقي الكامل للفيديو ده لو خلص (للتحميل من غير موسيقى). */
    fun completeFor(key: String): Track? = track?.takeIf { it.key == key && it.complete }

    /** أي كتابة للحالة من شغل فيديو قديم بتتشال: الحالة والأرقام دايمًا للفيديو اللي شغال دلوقتي بس. */
    /** الفيديو ده مينفعش يتشال منه الموسيقى (بث مباشر مثلًا): رسالة واضحة، والفيديو شغال بصوته. */
    @Synchronized fun noSource() { if (enabled) _status.value = Status(on = true, error = "الفيديو ده بث مباشر، شيل الموسيقى مش متاح فيه. شغال بصوته العادي") }

    @Synchronized private fun post(key: String, st: Status) { if (activeKey == key) _status.value = st }

    private fun retire(t: Track?) { if (t != null) scope.launch { delay(2000); t.close() } }

    private fun start(key: String, source: String) {
        if (key == activeKey && job?.isActive == true) return
        if (key == activeKey && track?.complete == true) return
        if (!OrtNet.available(app)) { _status.value = Status(on = true, error = "شيل الموسيقى مش متاح دلوقتي، الفيديو شغال بصوته العادي"); return }
        job?.cancel()
        activeKey = key
        firstReadyMs = -1; doneMs = -1
        job = scope.launch {
            val t0 = System.nanoTime()
            try { process(key, source, t0) }
            catch (e: CancellationException) { throw e }
            catch (e: Throwable) {
                Log.e(TAG, "شيل الموسيقى فشل", e)
                post(key, Status(on = true, error = "شيل الموسيقى وقف، الفيديو شغال بصوته العادي"))
            }
            // الفيديو الحالي خلص: نجهّز كل اللي في القايمة من غير موسيقى في الخلفية (واحد ورا التاني)، فأي فيديو يخش يبدأ نقي من أول ثانية
            prefetchQueue(key)
        }
    }

    /** طابور التالي (المفتاح + مصدر الصوت)، بالترتيب. كل واحد بيتحفظ في الكاش، ولو اتعمل قبل كده ما بيتعملش تاني. */
    @Volatile private var queue: List<Pair<String, String>> = emptyList()
    private val prepared = java.util.Collections.synchronizedSet(HashSet<String>())
    fun setNext(key: String?, source: String?) { setQueue(if (key != null && source != null) listOf(key to source) else emptyList()) }
    @Synchronized fun setQueue(items: List<Pair<String, String>>) {
        queue = items.take(20)
        // لو مفيش شغل دلوقتي (الحالي خلص)، نبدأ نجهّز الطابور على طول في نفس الخانة (مفيش شغلين بيكتبوا مع بعض)
        if (enabled && job?.isActive != true && queue.any { it.first !in prepared && it.first != activeKey }) {
            val cur = activeKey
            job = scope.launch { prefetchQueue(cur) }
        }
    }
    private suspend fun prefetchQueue(currentKey: String?) {
        while (enabled) {
            val n = queue.firstOrNull { it.first != currentKey && it.first !in prepared } ?: break
            runCatching { process(n.first, n.second, System.nanoTime(), bg = true) }
                .onSuccess { prepared += n.first; Log.i(TAG, "اتجهز من غير موسيقى: ${n.first}") }
                .onFailure { if (it is CancellationException) throw it; prepared += n.first; Log.w(TAG, "تجهيز فيديو في الطابور وقف", it) }
        }
    }

    /** bg = تجهيز في الخلفية للفيديو اللي بعده: بيتحفظ في الكاش بس، من غير ما يلمس المشغّل ولا الحالة. */
    private suspend fun process(key: String, source: String, t0: Long, bg: Boolean = false) {
        if (!bg) { post(key, Status(on = true, working = true, percent = 0)); mutedWindows = 0 }
        val d = dir()
        val idx = File(d, "index.json")
        val index = runCatching { JSONObject(idx.readText()) }.getOrDefault(JSONObject())
        fun finalFile(sha: String) = File(d, "$sha.pure")
        fun metaFile(sha: String) = File(d, "$sha.json")
        fun openDone(sha: String): Boolean {
            val m = runCatching { JSONObject(metaFile(sha).readText()) }.getOrNull() ?: return false
            val f = finalFile(sha); if (!m.optBoolean("complete") || !f.exists()) return false
            val frames = m.getInt("frames")
            // ملف ناقص أو قديم ما يتعلنش 100%: لازم حجمه يطابق عدد الفريمات بالظبط
            if (f.length() != frames * 4L) { Log.w(TAG, "كاش ناقص ${f.length()} من ${frames * 4L}، هيتعمل من الأول"); f.delete(); metaFile(sha).delete(); return false }
            f.setLastModified(System.currentTimeMillis())
            if (bg) return true
            track = Track(RandomAccessFile(f, "r").channel, frames, f, key).also { it.publish(longArrayOf(0, frames.toLong())); it.complete = true }
            if (activeKey != key) return true
            firstReadyMs = (System.nanoTime() - t0) / 1_000_000; doneMs = firstReadyMs
            post(key, Status(on = true, working = false, percent = 100))
            return true
        }
        index.optString(key).takeIf { it.isNotEmpty() }?.let { if (openDone(it)) return }

        val kh = sha256(key.toByteArray()).take(16)
        val src = if (source.startsWith("http")) File(d, "src-$kh.audio").also { download(source, it) } else File(source)
        currentCoroutineContext().ensureActive()
        val sha = sha256File(src)
        index.put(key, sha); idx.writeText(index.toString())
        if (openDone(sha)) return

        val pcm = File(d, "pcm-$kh.raw")
        val myJob = currentCoroutineContext()[Job]
        val dec = PcmDecoder.decode(src, pcm) { myJob?.isActive == false }
        if (source.startsWith("http")) src.delete()
        val rate = dec.sampleRate
        val total44 = (dec.frames.toLong() * Spleeter.SR / rate).toInt()
        val plan = SegmentPlan(total44)
        val part = File(d, "$sha.part")
        val raf = RandomAccessFile(part, "rw").apply { setLength(total44.toLong() * 4) }
        val out = raf.channel
        val t = Track(out, total44, part, key); if (!bg) track = t
        val inCh = RandomAccessFile(pcm, "r").channel
        var ok = false
        val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
        try {
            OrtNet(app, threads).use { net ->
                val sp = Spleeter(net)
                val asm = Assembler(plan) { s, l, r ->
                    val bb = ByteBuffer.allocate(l.size * 4).order(ByteOrder.LITTLE_ENDIAN)
                    for (k in l.indices) bb.putShort(toS(l[k])).putShort(toS(r[k]))
                    bb.flip(); out.write(bb, s.toLong() * 4)
                }
                val done = BooleanArray(plan.count)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val i = plan.next(if (bg) 0 else playhead44, done) ?: break
                    val (l, r) = readInput(inCh, dec.frames, rate, plan.inputStart(i), plan.seg)
                    val (vl, vr) = sp.separate(l, r)
                    // ممنوع الكتم: أي نص ثانية النقي فيها صامت والأصلي مسموع بترجع للأصلي
                    val restored = MuteGuard.apply(vl, l) + MuteGuard.apply(vr, r)
                    if (restored > 0 && !bg) { mutedWindows += restored; Log.w(TAG, "جزء $i: $restored نافذة كانت هتتكتم ورجعت للأصلي") }
                    asm.accept(i, vl, vr); done[i] = true
                    t.publish(asm.ready.ranges().flatMap { listOf(it.first, it.second) }.toLongArray())
                    if (bg) continue
                    if (firstReadyMs < 0 && activeKey == key) firstReadyMs = (System.nanoTime() - t0) / 1_000_000
                    post(key, Status(on = true, working = true, percent = (asm.ready.covered() * 100 / maxOf(1, total44)).toInt()))
                }
                // 100% يعني كل فريم في الفيديو اتعمله نقي، مش آخر جزء وخلاص
                if (asm.ready.covered().toLong() != total44.toLong()) error("النقي غطى ${asm.ready.covered()} من $total44")
            }
            currentCoroutineContext().ensureActive()
            if (!bg && activeKey != key) throw CancellationException("فيديو تاني")
            ok = true
        } finally {
            inCh.close(); pcm.delete()
            // اتلغى (فيديو تاني أو المفتاح اتقفل): نقفل الملف ونمسح الناقص
            if (!ok) { if (track === t) track = null; retire(t); part.delete() }
        }
        if (!bg) doneMs = (System.nanoTime() - t0) / 1_000_000
        out.force(false)
        if (part.length() == total44 * 4L && part.renameTo(finalFile(sha))) {
            t.file = finalFile(sha)
            val tmp = File(d, "$sha.json.tmp")
            tmp.writeText(JSONObject().put("frames", total44).put("complete", true).put("model", "spleeter2-fp16").toString())
            if (!tmp.renameTo(metaFile(sha))) tmp.delete()
        } else Log.w(TAG, "الملف النقي ما اتحفظش في الكاش (حجم ${part.length()} من ${total44 * 4L}); الصوت شغال من الذاكرة بس")
        t.complete = true
        if (bg) { t.close(); trimCache(d, setOf(t.file.path)); return }
        post(key, Status(on = true, working = false, percent = 100))
        Log.i(TAG, "خلص: أول جزء ${firstReadyMs}ms، الكل ${doneMs}ms، ${plan.count} جزء، rate=$rate")
        trimCache(d, setOf(t.file.path))
    }

    /** تحميلات «من غير موسيقى» بتتفصل واحد ورا التاني (الموديل تقيل على الذاكرة)، والباقي مستني دوره. */
    private val dlGate = Semaphore(1)

    /**
     * شيل الموسيقى من صوت كامل للتحميل أو لملف من التليفون، من غير ما يلمس المشغّل ولا الحالة ولا الكاش
     * (نفس خط process: فك → Spleeter → MuteGuard → تجميع الأجزاء). source = رابط صوت أو مسار ملف (صوت أو فيديو).
     * لو الفيديو ده خلص نقي قبل كده (key) بيتنسخ على طول. onProgress من 0 لـ100 بيتحرك مع كل جزء.
     * بيرجّع (ملف PCM 44100 ستيريو 16 بت، عدد الفريمات).
     */
    suspend fun separateToFile(ctx: Context, source: String, out: File, key: String? = null, onProgress: (Int) -> Unit): Pair<File, Int> = withContext(Dispatchers.Default) {
        init(ctx)
        cachedFor(key)?.let { (f, frames) ->
            if (runCatching { f.copyTo(out, overwrite = true) }.isSuccess && out.length() == frames * 4L) { onProgress(100); return@withContext out to frames }
        }
        if (!OrtNet.available(app)) error("شيل الموسيقى مش متاح على الموبايل ده")
        onProgress(0)
        dlGate.withPermit {
            val work = File(out.parentFile, "sep-" + java.util.UUID.randomUUID()).apply { mkdirs() }
            try {
                val remote = source.startsWith("http")
                val src = if (remote) File(work, "src.audio").also { f -> eg.eldabaa.tube.net.HdDownload.fetch(source, f) { onProgress(it * 15 / 100) } } else File(source)
                ensureActive()
                val pcm = File(work, "in.raw")
                val myJob = coroutineContext[Job]
                val dec = PcmDecoder.decode(src, pcm) { myJob?.isActive == false }
                ensureActive()
                if (remote) src.delete()
                onProgress(20)
                val rate = dec.sampleRate
                val total44 = (dec.frames.toLong() * Spleeter.SR / rate).toInt()
                if (total44 <= 0) error("الملف مفيهوش صوت")
                val plan = SegmentPlan(total44)
                val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
                RandomAccessFile(out, "rw").use { raf ->
                    raf.setLength(total44.toLong() * 4)
                    val oc = raf.channel
                    RandomAccessFile(pcm, "r").channel.use { inCh ->
                        OrtNet(app, threads).use { net ->
                            val sp = Spleeter(net)
                            val asm = Assembler(plan) { s, l, r ->
                                val bb = ByteBuffer.allocate(l.size * 4).order(ByteOrder.LITTLE_ENDIAN)
                                for (k in l.indices) bb.putShort(toS(l[k])).putShort(toS(r[k]))
                                bb.flip(); oc.write(bb, s.toLong() * 4)
                            }
                            for (i in 0 until plan.count) {
                                ensureActive()
                                val (l, r) = readInput(inCh, dec.frames, rate, plan.inputStart(i), plan.seg)
                                val (vl, vr) = sp.separate(l, r)
                                MuteGuard.apply(vl, l); MuteGuard.apply(vr, r)   // ممنوع الكتم
                                asm.accept(i, vl, vr)
                                onProgress(20 + (i + 1) * 80 / plan.count)
                            }
                            if (asm.ready.covered() != total44.toLong()) error("النقي غطى ${asm.ready.covered()} من $total44")
                        }
                    }
                    oc.force(false)
                }
                if (out.length() != total44 * 4L) error("الصوت النقي ناقص")
                out to total44
            } finally { work.deleteRecursively() }
        }
    }

    /** الصوت النقي الكامل لو موجود: للفيديو الشغال، أو في الكاش بالمفتاح. */
    private fun cachedFor(key: String?): Pair<File, Int>? {
        if (key == null) return null
        completeFor(key)?.let { t -> if (t.file.length() == t.frames * 4L) return t.file to t.frames }
        val d = dir()
        val sha = runCatching { JSONObject(File(d, "index.json").readText()).optString(key) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val m = runCatching { JSONObject(File(d, "$sha.json").readText()) }.getOrNull() ?: return null
        val f = File(d, "$sha.pure")
        val frames = m.optInt("frames", -1)
        return if (m.optBoolean("complete") && frames > 0 && f.length() == frames * 4L) f to frames else null
    }

    /** المدخل بـ44100 لجزء: من الملف المؤقت، ولو المعدل مختلف بنحوّل بفلتر sinc. */
    private fun readInput(ch: FileChannel, frames: Int, rate: Int, start44: Int, len: Int): Pair<FloatArray, FloatArray> {
        fun read(from: Int, n: Int): Pair<FloatArray, FloatArray> {
            val l = FloatArray(n); val r = FloatArray(n)
            val a = maxOf(0, from); val b = minOf(frames, from + n)
            if (b > a) {
                val bb = ByteBuffer.allocate((b - a) * 4).order(ByteOrder.LITTLE_ENDIAN)
                var pos = a.toLong() * 4
                while (bb.hasRemaining()) { val k = ch.read(bb, pos); if (k <= 0) break; pos += k }
                bb.flip()
                for (k in a - from until b - from) { if (bb.remaining() < 4) break; l[k] = bb.short / 32768f; r[k] = bb.short / 32768f }
            }
            return l to r
        }
        if (rate == Spleeter.SR) return read(start44, len)
        val p0 = start44.toDouble() * rate / Spleeter.SR
        val pad = 64
        val a = kotlin.math.floor(p0).toInt() - pad
        val n = (len.toLong() * rate / Spleeter.SR).toInt() + 2 * pad + 2
        val (l, r) = read(a, n)
        val st = p0 - a
        return Resampler.resample(l, rate, Spleeter.SR, len, st) to Resampler.resample(r, rate, Spleeter.SR, len, st)
    }

    private fun toS(x: Float): Short = (x.coerceIn(-1f, 1f) * 32767).toInt().toShort()

    /** نفس تحميل الفيديو المحروس: كل جزء من مكانه، والحجم كامل، وإلا يفشل (مفيش صوت ناقص يتعلن 100%). */
    private fun download(url: String, f: File) = eg.eldabaa.tube.net.HdDownload.fetch(url, f) {}

    /** الكاش لحد 1.5 جيجا: الأقدم يتمسح الأول، بس عمره ما يمسح اللي شغال دلوقتي ولا اللي لسه متحفظ. */
    private fun trimCache(d: File, keep: Set<String>) {
        val protect = keep + listOfNotNull(track?.file?.path)
        val files = d.listFiles { f -> f.name.endsWith(".pure") }?.sortedBy { it.lastModified() } ?: return
        var size = files.sumOf { it.length() }
        for (f in files) {
            if (size <= CACHE_LIMIT) break
            if (f.path in protect) continue
            size -= f.length(); f.delete(); File(d, f.nameWithoutExtension + ".json").delete()
        }
    }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private fun sha256File(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s -> val buf = ByteArray(1 shl 16); while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** الصوت النقي لفيديو واحد: 44100 ستيريو 16 بت، ومعاه الأجزاء الجاهزة. */
    class Track(private val ch: FileChannel, val frames: Int, @Volatile var file: File, val key: String) {
        @Volatile private var ranges = LongArray(0)
        @Volatile var complete = false
        fun publish(r: LongArray) { ranges = r }
        /** نهاية المدى الجاهز اللي فيه f، أو -1. */
        fun readyEnd(f: Long): Long {
            val r = ranges
            var lo = 0; var hi = r.size / 2 - 1
            while (lo <= hi) {
                val m = (lo + hi) ushr 1
                if (f < r[2 * m]) hi = m - 1 else if (f >= r[2 * m + 1]) lo = m + 1 else return r[2 * m + 1]
            }
            return -1
        }
        fun close() { runCatching { ch.close() } }
        fun read(from: Long, n: Int, dst: ShortArray) {
            java.util.Arrays.fill(dst, 0, 2 * n, 0)
            val a = maxOf(0L, from); val b = minOf(frames.toLong(), from + n)
            if (b <= a) return
            val bb = ByteBuffer.allocate(((b - a) * 4).toInt()).order(ByteOrder.LITTLE_ENDIAN)
            var pos = a * 4
            while (bb.hasRemaining()) { val k = ch.read(bb, pos); if (k <= 0) break; pos += k }
            bb.flip()
            var o = ((a - from) * 2).toInt()
            while (bb.remaining() >= 2 && o < 2 * n) dst[o++] = bb.short
        }
    }
}
