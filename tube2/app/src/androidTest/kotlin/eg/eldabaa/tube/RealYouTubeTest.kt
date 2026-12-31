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
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.player.PlaybackService
import eg.eldabaa.tube.pure.PureEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * يوتيوب الحقيقي: فيديوهات عشوائية من بحث حقيقي (أناشيد، أغاني، شورتس، كلام بموسيقى، طويل)،
 * كل واحد بيتشغّل في التطبيق نفسه وشيل الموسيقى شغال، ولازم يكمل من أوله لآخره:
 * يبدأ فورًا، ما يقفش، والصوت النقي يخلص ويتسمع. النتيجة PASS / FAIL / BLOCKED لكل فيديو.
 */
@RunWith(AndroidJUnit4::class)
class RealYouTubeTest {
    @get:Rule val notif: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun <T> main(block: () -> T): T { val box = arrayOfNulls<Any>(1); inst.runOnMainSync { box[0] = block() }; @Suppress("UNCHECKED_CAST") return box[0] as T }

    private val queries = listOf(
        "أنشودة", "اناشيد اسلامية", "أغنية عربية", "اغاني مصرية", "قصيدة مغناة", "shorts اناشيد",
        "اعلان تجاري", "فيديو تعليمي بموسيقى", "وصفة طبخ", "قصص اطفال", "قرآن تلاوة", "مقطع مضحك shorts",
    )

    @Test fun randomRealVideos_endToEnd() {
        val seed = InstrumentationRegistry.getArguments().getString("tube.seed")?.toLongOrNull() ?: System.currentTimeMillis()
        val rnd = kotlin.random.Random(seed)
        val want = 8
        val budgetEnd = System.currentTimeMillis() + 25 * 60_000L   // مهلة كلية: التجربة ما تعلقش الـCI
        // 1) نختار فيديوهات من بحث حقيقي
        val picks = ArrayList<VideoItem>()
        var blocked: String? = null
        for (q in queries.shuffled(rnd)) {
            if (picks.size >= want || System.currentTimeMillis() > budgetEnd - 20 * 60_000L) break
            val res = runCatching { runBlocking { kotlinx.coroutines.withTimeout(25_000) { Extractor.search(q) } } }
            res.exceptionOrNull()?.let { blocked = "${it.javaClass.simpleName}: ${it.message?.take(160)}"; Log.w("TUBE_RESULT", "real youtube search '$q' failed: $blocked") }
            val ok = res.getOrNull().orEmpty().filter { it.durationSec in 15..300 && picks.none { p -> p.url == it.url } }
            ok.shuffled(rnd).firstOrNull()?.let { picks.add(it) }
        }
        if (picks.isEmpty()) {
            Log.i("TUBE_RESULT", "real youtube: BLOCKED (seed=$seed) — youtube refused this runner: $blocked")
            assumeTrue("يوتيوب رافض الجهاز ده: $blocked", false)
        }
        File(ctx.cacheDir, "pure").deleteRecursively()
        main { PureEngine.init(ctx); PureEngine.setEnabled(true) }
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val c: MediaController = MediaController.Builder(ctx, token).buildAsync().get(10, java.util.concurrent.TimeUnit.SECONDS)
        var pass = 0; var fail = 0; var blockedCount = 0
        for ((i, v) in picks.withIndex()) {
            if (System.currentTimeMillis() > budgetEnd) { Log.i("TUBE_RESULT", "real #${i + 1} SKIPPED: time budget over url=${v.url}"); continue }
            PureEngine.pureFrames.set(0)
            // قبل التشغيل: بيانات الفيديو نفسها. لو يوتيوب رفض الجهاز ده (بوت/تسجيل دخول/403/429) = BLOCKED بسببه بالظبط، غير كده FAIL
            val tl = System.currentTimeMillis()
            val pre = runCatching { runBlocking { kotlinx.coroutines.withTimeout(40_000) { Extractor.load(v.url) } } }
            val preErr = pre.exceptionOrNull()
            if (preErr != null) {
                var c: Throwable? = preErr; val chain = StringBuilder()
                while (c != null) { chain.append(c.javaClass.simpleName).append(": ").append(c.message?.take(140)).append(" <- "); c = c.cause }
                val why = chain.toString()
                // فيديو اتشال أو مقفول في البلد = مش عيب فينا، بيتسجل BLOCKED بسببه
                val isBlock = Regex("SignInConfirmNotBot|ReCaptcha|not a bot|Sign in|LOGIN_REQUIRED|403|429|ContentNotAvailable|UNPLAYABLE|GeographicRestriction|AgeRestricted|Private", RegexOption.IGNORE_CASE).containsMatchIn(why)
                if (isBlock) blockedCount++ else fail++
                Log.i("TUBE_RESULT", "real #${i + 1} ${if (isBlock) "BLOCKED" else "FAIL"} load ${System.currentTimeMillis() - tl}ms: $why url=${v.url}")
                continue
            }
            Log.i("TUBE_RESULT", "real #${i + 1} load ok ${System.currentTimeMillis() - tl}ms hls=${pre.getOrNull()?.hlsUrl != null} audio=${pre.getOrNull()?.audioUrl != null}")
            val t0 = System.currentTimeMillis()
            main {
                c.setMediaItem(MediaItem.Builder().setMediaId(v.url).setRequestMetadata(
                    MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(v.url)).build()).build())
                c.prepare(); c.play()
            }
            while (!main { c.isPlaying } && System.currentTimeMillis() - t0 < 20_000) Thread.sleep(50)
            val started = System.currentTimeMillis() - t0
            if (!main { c.isPlaying }) {
                val err = main { c.playerError?.let { "${it.errorCodeName}: ${it.cause?.message?.take(160)}" } } ?: "state=${main { c.playbackState }}"
                val isBlock = Regex("403|429").containsMatchIn(err)
                if (isBlock) blockedCount++ else fail++
                Log.i("TUBE_RESULT", "real #${i + 1} ${if (isBlock) "BLOCKED" else "FAIL"} start: ${v.durationSec}s short=${v.isShort} err=$err url=${v.url}")
                continue
            }
            // 2) لحد ما الشيل يخلص (أو مهلة على قد طول الفيديو)
            val limit = minOf(60_000 + v.durationSec * 1500, budgetEnd - t0)
            var last = main { c.currentPosition }; var stalls = 0; var err: String? = null
            while (PureEngine.doneMs < 0 && System.currentTimeMillis() - t0 < limit) {
                Thread.sleep(1000)
                PureEngine.status.value.error?.let { err = it }
                if (err != null) break
                val pos = main { c.currentPosition }
                val ended = main { c.playbackState } == androidx.media3.common.Player.STATE_ENDED
                val playing = main { c.isPlaying }
                if (!ended && playing.not() && pos - last < 500) stalls++
                if (ended) { main { c.seekTo(0); c.play() }; last = 0 } // فيديو قصير خلص قبل الشيل: نعيده (والعداد يبدأ من الأول)
                else last = pos
            }
            // 3) نسمع النقي فعلًا: نرجع لأول الفيديو ونشغّل 4 ثواني
            main { c.seekTo(0); c.play() }; Thread.sleep(4000)
            val pureFrames = PureEngine.pureFrames.get()
            val done = PureEngine.doneMs; val first = PureEngine.firstReadyMs
            val ok = err == null && done > 0 && pureFrames > 0 && stalls == 0 && started <= 8000
            if (ok) pass++ else fail++
            Log.i("TUBE_RESULT", "real #${i + 1} ${if (ok) "PASS" else "FAIL"}: ${v.durationSec}s short=${v.isShort} start=${started}ms firstPure=${first}ms allPure=${done}ms stalls=$stalls pureFrames=$pureFrames restoredMuted=${PureEngine.mutedWindows} err=$err title=${v.title.take(40)} url=${v.url}")
        }
        main { c.stop(); c.release(); PureEngine.setCurrent(null, null); PureEngine.setEnabled(false) }
        Log.i("TUBE_RESULT", "real youtube summary (seed=$seed): PASS $pass / FAIL $fail / BLOCKED $blockedCount of ${picks.size}")
        // البوابة: 8 PASS وصفر FAIL. أي BLOCKED/SKIPPED يخلي النتيجة BLOCKED مش PASS
        Log.i("TUBE_RESULT", "real youtube gate: " + when { fail > 0 -> "FAIL"; pass >= want -> "PASS"; else -> "BLOCKED" } + " ($pass/$want)")
        assertEquals("فيديوهات فشلت: $fail", 0, fail)
    }
}
