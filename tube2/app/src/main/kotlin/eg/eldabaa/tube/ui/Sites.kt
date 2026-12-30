package eg.eldabaa.tube.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import eg.eldabaa.tube.R
import eg.eldabaa.tube.core.Site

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

/**
 * الموقع جوه التطبيق. كل موقع ليه ملف متصفح لوحده (لو التليفون بيدعم)، فالدخول بتاعه محفوظ لوحده.
 * روابط يوتيوب بتتفتح في مشغلنا مش في صفحة الويب.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SiteBrowser(tile: SiteTile, onClose: () -> Unit, onYoutubeLink: (String) -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    BackHandler { val w = web; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(tile.icon), contentDescription = null, modifier = Modifier.size(28.dp))
            Text(tile.name, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 8.dp).weight(1f))
            if (!tile.site.canDownload) Text("فتح بس، من غير تحميل", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onClose) { Text("رجوع") }
        }
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
            WebView(c).apply {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                    runCatching {
                        ProfileStore.getInstance().getOrCreateProfile(tile.site.name)
                        WebViewCompat.setProfile(this, tile.site.name)
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, req: android.webkit.WebResourceRequest): Boolean {
                        val u = req.url.toString()
                        if (!u.startsWith("https://")) return true // HTTPS بس
                        val l = eg.eldabaa.tube.core.VideoLinks.parse(u)
                        if (l?.youtubeId != null) { onYoutubeLink(l.url); return true }
                        return false
                    }
                }
                loadUrl(tile.home)
                web = this
            }
        })
    }
}
