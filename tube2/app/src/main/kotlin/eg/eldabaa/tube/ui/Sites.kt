package eg.eldabaa.tube.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import eg.eldabaa.tube.R
import eg.eldabaa.tube.core.AdBlock
import eg.eldabaa.tube.core.Site
import org.json.JSONTokener
import java.io.ByteArrayInputStream

data class SiteTile(val site: Site, val name: String, val home: String, val icon: Int)

val SITE_TILES = listOf(
    SiteTile(Site.YOUTUBE, "يوتيوب", "https://m.youtube.com", R.drawable.ic_platform_youtube),
    SiteTile(Site.YOUTUBE_MUSIC, "يوتيوب ميوزك", "https://music.youtube.com", R.drawable.ic_platform_youtubemusic),
    SiteTile(Site.FACEBOOK, "فيسبوك", "https://m.facebook.com", R.drawable.ic_platform_facebook),
    SiteTile(Site.INSTAGRAM, "إنستجرام", "https://www.instagram.com", R.drawable.ic_platform_instagram),
    SiteTile(Site.TIKTOK, "تيك توك", "https://www.tiktok.com", R.drawable.ic_platform_tiktok),
    SiteTile(Site.X, "إكس", "https://x.com", R.drawable.ic_platform_x),
    SiteTile(Site.SNAPCHAT, "سناب شات", "https://www.snapchat.com", R.drawable.ic_platform_snapchat),
    SiteTile(Site.TELEGRAM, "تليجرام", "https://web.telegram.org", R.drawable.ic_platform_telegram),
    SiteTile(Site.SOUNDCLOUD, "ساوند كلاود", "https://m.soundcloud.com", R.drawable.ic_platform_soundcloud),
    SiteTile(Site.VIMEO, "فيميو", "https://vimeo.com", R.drawable.ic_platform_vimeo),
    SiteTile(Site.DAILYMOTION, "ديلي موشن", "https://www.dailymotion.com", R.drawable.ic_platform_dailymotion),
    SiteTile(Site.TWITCH, "تويتش", "https://m.twitch.tv", R.drawable.ic_platform_twitch),
    SiteTile(Site.PINTEREST, "بنترست", "https://www.pinterest.com", R.drawable.ic_platform_pinterest),
    SiteTile(Site.REDDIT, "ريديت", "https://www.reddit.com", R.drawable.ic_platform_reddit),
    SiteTile(Site.THREADS, "ثريدز", "https://www.threads.net", R.drawable.ic_platform_threads),
    SiteTile(Site.SPOTIFY, "سبوتيفاي", "https://open.spotify.com", R.drawable.ic_platform_spotify),
)

/** الـ16 بلاطة بلوجو كل موقع. */
@Composable
fun SitesGrid(onOpen: (SiteTile) -> Unit) {
    LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(8.dp)) {
        items(SITE_TILES, key = { it.site.name }) { t ->
            Column(
                Modifier.padding(6.dp).clickable { onOpen(t) }, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 2.dp, modifier = Modifier.size(56.dp)) {
                    Image(painterResource(t.icon), contentDescription = t.name, modifier = Modifier.padding(10.dp))
                }
                Text(t.name, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** رد فاضي مكان طلب الإعلان أو التتبع. */
private fun emptyResponse() = WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

private fun hostIs(host: String?, vararg roots: String): Boolean {
    val h = host?.lowercase()?.trimEnd('.') ?: return false
    return roots.any { h == it || h.endsWith(".$it") }
}

/**
 * بيدور في صفحة فيسبوك على روابط الفيديو ويرجّع أعلى جودة: HD الأول (browser_native_hd_url / playable_url_quality_hd / hd_src)،
 * وبعدين SD، وبعدين أي <video> رابطه https. أول فيديو في الصفحة بأعلى جودة هو اللي بيكسب.
 */
private const val FB_VIDEO_JS = """(function(){
  var best = null, bestQ = -1;
  function add(u, q) {
    if (typeof u !== 'string' || u.indexOf('https://') !== 0) return;
    if (q > bestQ) { best = u; bestQ = q; }
  }
  var rank = {browser_native_hd_url: 6, playable_url_quality_hd: 6, hd_src_no_ratelimit: 5, hd_src: 5,
              browser_native_sd_url: 3, playable_url: 3, sd_src_no_ratelimit: 2, sd_src: 2};
  var html = document.documentElement.innerHTML;
  var re = /"(browser_native_hd_url|playable_url_quality_hd|hd_src_no_ratelimit|hd_src|browser_native_sd_url|playable_url|sd_src_no_ratelimit|sd_src)":"((?:[^"\\]|\\.)*)"/g;
  var m, n = 0;
  while ((m = re.exec(html)) !== null && n < 5000) { n++; try { add(JSON.parse('"' + m[2] + '"'), rank[m[1]]); } catch (e) {} }
  var ds = document.querySelectorAll('[data-store]');
  for (var i = 0; i < ds.length; i++) {
    try { var o = JSON.parse(ds[i].getAttribute('data-store')); add(o.hdSrc || o.hd_src, 5); add(o.src, 2); } catch (e) {}
  }
  var vs = document.querySelectorAll('video, video source');
  for (var j = 0; j < vs.length; j++) add(vs[j].currentSrc || vs[j].src, 1);
  return best || '';
})()"""

/** رابط فيديو فيسبوك حقيقي: https ومن سيرفرات فيسبوك بس. */
private fun isFacebookVideoUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val u = Uri.parse(url)
    return u.scheme == "https" && hostIs(u.host, "fbcdn.net", "facebook.com")
}

private fun downloadFacebook(ctx: Context, url: String, userAgent: String?) {
    val name = "فيسبوك-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
    val r = runCatching {
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("فيديو فيسبوك")
            .setDescription("أعلى جودة موجودة")
            .setMimeType("video/mp4")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "EldabaaTube/$name.mp4")
        if (!userAgent.isNullOrBlank()) req.addRequestHeader("User-Agent", userAgent)
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
    }
    Toast.makeText(ctx, if (r.isSuccess) "التحميل بدأ بأعلى جودة موجودة، هتلاقيه في مجلد التنزيلات" else "التحميل ما بدأش، جرّب تاني",
        Toast.LENGTH_LONG).show()
}

/** جوجل بيمنع الدخول جوه أي متصفح داخل تطبيق، فصفحة الدخول بتتفتح في متصفح التليفون. */
private fun openGoogleSignIn(ctx: Context, url: String) {
    val ok = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    Toast.makeText(ctx,
        if (ok) "جوجل مش بيسمح بالدخول من جوه التطبيقات، فتحنا صفحة الدخول في متصفح التليفون"
        else "جوجل مش بيسمح بالدخول من جوه التطبيقات، ومفيش متصفح على التليفون يفتح الصفحة",
        Toast.LENGTH_LONG).show()
}

/**
 * الموقع جوه التطبيق. كل موقع ليه ملف متصفح لوحده (لو التليفون بيدعم)، فالدخول بتاعه محفوظ لوحده؛
 * لو مش بيدعم، الكوكيز بتتحفظ للكل مع بعض وبتتكتب على التليفون أول ما التطبيق يروح الخلفية.
 * الإعلانات والتتبع محجوبين (AdBlock). روابط يوتيوب بتتفتح في مشغلنا مش في صفحة الويب.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SiteBrowser(tile: SiteTile, onClose: () -> Unit, onYoutubeLink: (String) -> Unit) {
    val ctx = LocalContext.current
    var web by remember { mutableStateOf<WebView?>(null) }
    var host by remember { mutableStateOf<String?>(Uri.parse(tile.home).host) }
    var sharedCookies by remember { mutableStateOf(false) }
    var cookies by remember { mutableStateOf<CookieManager?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) cookies?.flush() }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs); cookies?.flush() }
    }
    BackHandler { val w = web; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    val isFacebook = tile.site.canDownload && hostIs(host, "facebook.com", "fb.watch")
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(tile.icon), contentDescription = null, modifier = Modifier.size(28.dp))
            Text(tile.name, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 8.dp).weight(1f))
            if (!tile.site.canDownload) Text("فتح بس، من غير تحميل", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isFacebook) TextButton(onClick = {
                web?.let { w ->
                    w.evaluateJavascript(FB_VIDEO_JS) { res ->
                        val url = runCatching { JSONTokener(res).nextValue() as? String }.getOrNull().orEmpty()
                        if (isFacebookVideoUrl(url)) downloadFacebook(ctx, url, w.settings.userAgentString)
                        else Toast.makeText(ctx, "مش لاقي فيديو في الصفحة دي. افتح الفيديو نفسه وشغّله، وبعدين دوس «تحميل الفيديو»",
                            Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text("تحميل الفيديو") }
            TextButton(onClick = onClose) { Text("رجوع") }
        }
        if (sharedCookies) Text(
            "تليفونك مش بيدعم دخول منفصل لكل موقع، فالدخول محفوظ للمواقع كلها مع بعض، ومفيش حاجة هتبوظ",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp),
        )
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
            WebView(c).apply {
                var jar: CookieManager? = null
                if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                    jar = runCatching {
                        val p = ProfileStore.getInstance().getOrCreateProfile(tile.site.name)
                        WebViewCompat.setProfile(this, tile.site.name)
                        p.cookieManager
                    }.getOrNull()
                }
                if (jar == null) sharedCookies = true
                val cm = jar ?: CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
                cookies = cm
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse? =
                        if (AdBlock.isBlocked(req.url.host)) emptyResponse() else null

                    override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                        val u = req.url.toString()
                        if (!u.startsWith("https://")) return true // HTTPS بس
                        val h = req.url.host
                        if (AdBlock.isBlocked(h)) return true
                        if (req.isForMainFrame && hostIs(h, "accounts.google.com")) { openGoogleSignIn(view.context, u); return true }
                        val l = eg.eldabaa.tube.core.VideoLinks.parse(u)
                        if (l?.youtubeId != null) { onYoutubeLink(l.url); return true }
                        return false
                    }

                    override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                        host = url?.let { Uri.parse(it).host }
                    }
                }
                loadUrl(tile.home)
                web = this
            }
        })
    }
}
