package eg.eldabaa.tube.net

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * خدمة في المقدمة (نوع dataSync) شغالة طول ما فيه تحميل: التحميلات بتكمّل لو خرجت من التطبيق أو قفلت الشاشة،
 * وإشعار بالعربي فيه عدد التحميلات ونسبتها. بتقفل لوحدها أول ما آخر تحميل يخلص.
 */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastShown = 0L
    private var lastCount = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        channel(this)
        foreground()
        scope.launch {
            combine(HdDownload.progress, HdDownload.names) { p, n -> p to n }.collect { (p, n) ->
                if (p.isEmpty()) {
                    ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collect
                }
                // تحديث الإشعار مرة كل ثانية تقريبًا (أو فورًا لو العدد اتغير) عشان مايتقلش على النظام
                val now = System.currentTimeMillis()
                if (p.size != lastCount || now - lastShown >= 1000) {
                    lastShown = now; lastCount = p.size
                    getSystemService(NotificationManager::class.java)?.notify(ID, build(p, n))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int { foreground(); return START_NOT_STICKY }

    /** أندرويد 15 بيحدد وقت للنوع ده: نقفل الخدمة بس (التحميل نفسه بيكمل طول ما التطبيق عايش). */
    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }

    private fun foreground() {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, ID, build(HdDownload.progress.value, HdDownload.names.value), type)
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun build(p: Map<String, Int>, n: Map<String, String>) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle(if (p.isEmpty()) "بيجهّز التحميل" else "شغال دلوقتي ${p.size} تحميل")
        .setContentText(p.entries.firstOrNull()?.let { (k, pc) -> "${n[k] ?: "تحميل"}: $pc%" } ?: "")
        .setProgress(100, if (p.isEmpty()) 0 else p.values.sum() / p.size, p.isEmpty())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setContentIntent(packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        })
        .build()

    companion object {
        private const val ID = 4207
        private const val CHANNEL = "downloads"

        private fun channel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, "التحميلات", NotificationManager.IMPORTANCE_LOW))
        }

        /** لو النظام رفض (التطبيق في الخلفية)، التحميل بيكمّل عادي جوه التطبيق. */
        fun start(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java)) }
                .onFailure { android.util.Log.w("DownloadService", "الخدمة ما اشتغلتش", it) }
        }
    }
}
