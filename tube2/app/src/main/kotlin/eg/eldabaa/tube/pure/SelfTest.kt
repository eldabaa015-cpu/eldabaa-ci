package eg.eldabaa.tube.pure

import android.content.Context
import android.util.Log
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

/**
 * تجربة على الموبايل نفسه (نسخة التجربة بس): فيديوهات يوتيوب عشوائية حقيقية (أناشيد، أغاني، شورتس، كلام بموسيقى)،
 * كل واحد بيتشال منه الموسيقى لآخره، والنتيجة PASS/FAIL/BLOCKED لكل فيديو بالأرقام. موبايل حقيقي = IP حقيقي، فيوتيوب ما يقفلش زي أجهزة الإنترنت.
 */
object SelfTest {
    val lines = MutableStateFlow<List<String>>(emptyList())
    val running = MutableStateFlow(false)
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queries = listOf("أنشودة", "اناشيد اسلامية", "أغنية عربية", "اغاني مصرية", "قصيدة مغناة", "اناشيد shorts",
        "فيديو تعليمي بموسيقى", "وصفة طبخ", "قصص اطفال", "مقطع مضحك shorts", "صفير البلبل")

    private fun log(s: String) { lines.value = lines.value + s; Log.i("TUBE_RESULT", s) }

    fun run(ctx: Context, want: Int = 10) {
        if (running.value) return
        running.value = true; lines.value = emptyList()
        job = scope.launch {
            val seed = System.currentTimeMillis(); val rnd = kotlin.random.Random(seed)
            var pass = 0; var fail = 0; var blocked = 0
            val wasOn = PureEngine.enabled
            try {
                File(ctx.cacheDir, "pure").listFiles()?.filter { it.name.endsWith(".pure") || it.name.endsWith(".json") }?.forEach { it.delete() }
                withContext(Dispatchers.Main) { PureEngine.setEnabled(true) }
                val picks = ArrayList<VideoItem>()
                for (q in queries.shuffled(rnd)) {
                    if (picks.size >= want) break
                    val r = runCatching { withTimeout(25_000) { Extractor.search(q) } }.getOrNull().orEmpty()
                        .filter { it.durationSec in 15..400 && picks.none { p -> p.url == it.url } }
                    r.shuffled(rnd).firstOrNull()?.let { picks += it }
                }
                log("اتختار ${picks.size} فيديو (seed=$seed)")
                for ((i, v) in picks.withIndex()) {
                    val t0 = System.currentTimeMillis()
                    val p = runCatching { withTimeout(40_000) { Extractor.load(v.url) } }
                    val err = p.exceptionOrNull()
                    if (err != null) { blocked++; log("${i + 1}) BLOCKED تحميل البيانات: ${err.javaClass.simpleName} — ${v.title.take(40)}"); continue }
                    val pl = p.getOrThrow(); val loadMs = System.currentTimeMillis() - t0
                    if (pl.hlsUrl != null || pl.audioUrl == null) { blocked++; log("${i + 1}) BLOCKED بث مباشر/مفيش صوت منفصل — ${v.title.take(40)}"); continue }
                    withContext(Dispatchers.Main) { PureEngine.setCurrent(v.url, pl.audioUrl) }
                    val limit = 60_000 + v.durationSec * 2_000
                    while (PureEngine.doneMs < 0 && PureEngine.status.value.error == null && System.currentTimeMillis() - t0 < limit) delay(500)
                    val st = PureEngine.status.value
                    val ok = PureEngine.doneMs > 0 && st.error == null && st.percent >= 100
                    if (ok) pass++ else fail++
                    log("${i + 1}) ${if (ok) "PASS" else "FAIL"} ${v.durationSec}ث${if (v.isShort) " شورت" else ""}: البيانات ${loadMs}مللي، أول جزء نقي ${PureEngine.firstReadyMs}مللي، الكل ${PureEngine.doneMs}مللي، نوافذ رجعت للأصلي ${PureEngine.mutedWindows}${st.error?.let { "، خطأ: $it" } ?: ""} — ${v.title.take(40)}")
                    withContext(Dispatchers.Main) { PureEngine.setCurrent(null, null) }
                }
            } catch (e: Throwable) { log("التجربة وقفت: ${e.javaClass.simpleName}") }
            finally {
                withContext(Dispatchers.Main) { PureEngine.setCurrent(null, null); PureEngine.setEnabled(wasOn) }
                log("النتيجة: PASS $pass / FAIL $fail / BLOCKED $blocked من ${pass + fail + blocked}")
                running.value = false
            }
        }
    }
}
