package eg.eldabaa.tube.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import eg.eldabaa.tube.BuildConfig
import eg.eldabaa.tube.core.UpdateFeed
import eg.eldabaa.tube.net.HdDownload
import eg.eldabaa.tube.net.OkDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/**
 * التحديث التلقائي: بيقرا فولدر التحديثات، ولو فيه رقم أعلى بينزّله بنسبة %، ويتأكد من البصمة والحزمة والرقم والشهادة،
 * وبعدين يفتح صفحة التثبيت (ولو السماح مش مفعّل بيفتح صفحة السماح الأول). مستحيل ينزّل نسخة أقدم.
 * كله لوحده: أول ما يلاقي نسخة أعلى بيبدأ ينزّلها، وأول ما تجهز بيفتح التثبيت مرة واحدة (والنسبة باينة طول الوقت).
 */
object Updater {
    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val u: UpdateFeed.Result.Update) : State
        data class Downloading(val u: UpdateFeed.Result.Update, val percent: Int) : State
        data class Ready(val u: UpdateFeed.Result.Update, val file: File) : State
        data class Failed(val arabic: String) : State
    }
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun check(ctx: Context) {
        if (_state.value is State.Checking || _state.value is State.Downloading) return
        _state.value = State.Checking
        val app = ctx.applicationContext
        scope.launch {
            var auto: UpdateFeed.Result.Update? = null
            _state.value = runCatching {
                val page = OkDownloader.instance.client.newCall(Request.Builder()
                    .url("https://drive.google.com/embeddedfolderview?id=${UpdateFeed.FOLDER_ID}")
                    .header("User-Agent", OkDownloader.USER_AGENT).build()).execute().use { it.body?.string() }
                when (val r = UpdateFeed.pick(page, BuildConfig.VERSION_CODE) { sha256(File(app.applicationInfo.sourceDir)) }) {
                    is UpdateFeed.Result.Update -> State.Available(r).also { auto = r }
                    UpdateFeed.Result.UpToDate -> State.UpToDate
                    is UpdateFeed.Result.Unverified -> State.Failed("تعذّر التحقق من التحديث. جرّب تاني")
                }
            }.getOrElse { State.Failed("تعذّر التحقق من التحديث. اتأكد من النت وجرّب تاني") }
            // لقى نسخة أعلى: التنزيل بيبدأ لوحده من غير ما يستنى دوسة
            auto?.let { if (_state.value is State.Available) download(app, it) }
        }
    }

    @Volatile private var foreground = false
    @Volatile private var openedFor = -1L          // النسخة اللي فتحنا لها التثبيت لوحده (مرة واحدة بس)
    @Volatile private var waitingPermission = false // فتحنا صفحة السماح ومستنيين يرجع
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** الشاشة ظهرت/اختفت: لو التحديث جاهز ولسه ما فتحناش التثبيت (أو رجع من صفحة السماح وفعّله) بنفتحه. */
    fun onForeground(ctx: Context, on: Boolean) {
        foreground = on
        if (on) autoOpen(ctx.applicationContext)
    }

    private fun autoOpen(app: Context) {
        val s = _state.value as? State.Ready ?: return
        if (!foreground) return   // التطبيق في الخلفية: نفتح أول ما يرجع
        val allowed = Build.VERSION.SDK_INT < 26 || app.packageManager.canRequestPackageInstalls()
        val code = s.u.code.toLong()
        val open = when {
            openedFor != code -> { openedFor = code; waitingPermission = !allowed; true }
            waitingPermission && allowed -> { waitingPermission = false; true }
            else -> false
        }
        if (open) main.post { runCatching { install(app, s.file) }.onFailure { android.util.Log.w("Updater", "فتح التثبيت", it) } }
    }

    fun download(ctx: Context, u: UpdateFeed.Result.Update) {
        if (_state.value is State.Downloading) return
        val app = ctx.applicationContext
        _state.value = State.Downloading(u, 0)
        scope.launch {
            val dir = File(app.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
            val f = File(dir, "tube-${u.code}.apk")
            _state.value = runCatching {
                HdDownload.fetch(u.url, f) { pc -> _state.value = State.Downloading(u, pc.coerceIn(0, 99)) }
                verify(app, f, u)
                State.Ready(u, f)
            }.getOrElse { e -> f.delete(); State.Failed(e.message?.takeIf { it.any { c -> c in 'ء'..'ي' } } ?: "التحديث ما اتحملش. جرّب تاني") }
            autoOpen(app)   // جاهز: التثبيت (أو صفحة السماح الأول) بيفتح لوحده مرة واحدة
        }
    }

    /** البصمة = اللي في الاسم، والحزمة نفس حزمتنا، والرقم جوه الملف = اللي في الاسم وأعلى من المتثبت، والشهادة نفس شهادتنا. */
    fun verify(ctx: Context, f: File, u: UpdateFeed.Result.Update) {
        if (sha256(f) != u.sha) error("الملف اللي اتحمل مش مطابق. التحديث اتلغى")
        val pm = ctx.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val info = pm.getPackageArchiveInfo(f.path, flags) ?: error("ملف التحديث بايظ")
        if (info.packageName != ctx.packageName) error("ملف التحديث مش للبرنامج ده")
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        if (code != u.code.toLong() || code <= BuildConfig.VERSION_CODE) error("رقم نسخة التحديث مش مظبوط")
        val mine = pm.getPackageInfo(ctx.packageName, flags).signingInfo?.apkContentsSigners?.map { sha256(it.toByteArray()) }?.toSet()
        val theirs = info.signingInfo?.apkContentsSigners?.map { sha256(it.toByteArray()) }?.toSet()
        if (mine.isNullOrEmpty() || mine != theirs) error("التحديث متوقّع بشهادة مختلفة. التحديث اتلغى")
    }

    /** لو السماح بالتثبيت مش مفعّل، بنفتح صفحته الأول، وبعد ما يرجع يدوس «ثبّت» تاني. */
    fun install(ctx: Context, f: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sha256(f: File): String = MessageDigest.getInstance("SHA-256").let { md ->
        f.inputStream().use { s -> val b = ByteArray(1 shl 16); while (true) { val n = s.read(b); if (n < 0) break; md.update(b, 0, n) } }
        md.digest().joinToString("") { "%02x".format(it) }
    }
    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
