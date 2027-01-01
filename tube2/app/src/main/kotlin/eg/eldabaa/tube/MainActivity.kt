package eg.eldabaa.tube

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import eg.eldabaa.tube.core.VideoLinks
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.player.PlaybackService
import eg.eldabaa.tube.ui.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var current by mutableStateOf<VideoItem?>(null)
    private var fullscreen by mutableStateOf(false)
    private var voiceText by mutableStateOf<String?>(null)
    private var site by mutableStateOf<SiteTile?>(null)
    private var channel by mutableStateOf<String?>(null)
    private var reel by mutableStateOf<Pair<List<VideoItem>, Int>?>(null)
    /** ملف صوت/فيديو جه من التليفون: مفتاح شغل «شيل الموسيقى من ملف». */
    private var pureFile by mutableStateOf<String?>(null)
    private var pendingStartMs = 0L

    private val voice = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        voiceText = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
    }
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store.get(this)
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        handleIntent(intent)
        eg.eldabaa.tube.update.Updater.check(this)   // تحديث تلقائي كل ما البرنامج يفتح
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TubeTheme {
                    var tab by rememberSaveable { mutableIntStateOf(0) }
                    val uiScope = rememberCoroutineScope()
                    val playing = current
                    BackHandler(enabled = playing != null || channel != null || reel != null) {
                        when { fullscreen -> setFull(false); channel != null -> channel = null; reel != null -> { reel = null; controller?.pause() }; else -> current = null }
                    }
                    val openChannel = channel
                    val openReel = reel
                    val openSite = site
                    val openFile = pureFile
                    if (openFile != null) {
                        PureFileScreen(openFile, onClose = { pureFile = null })
                    } else if (openReel != null && openChannel == null) {
                        ShortsReel(openReel.first, openReel.second, controller, onClose = { reel = null; controller?.pause() }) { v ->
                            // دوسة اسم القناة في الريل بتفتح القناة (VideoItem ما فيهوش رابط القناة، فبنجيبه من صفحة الفيديو)
                            uiScope.launch {
                                runCatching { Extractor.load(v.url) }.getOrNull()?.channelUrl?.let { controller?.pause(); channel = it }
                            }
                        }
                    } else if (openChannel != null) {
                        ChannelScreen(openChannel, store, onOpen = { channel = null; open(it) }, onClose = { channel = null })
                    } else if (playing != null) {
                        PlayerScreen(controller, playing, store, fullscreen, ::setFull, ::open, ::enterPip, onChannel = { channel = it })
                    } else if (openSite != null) {
                        SiteBrowser(openSite, onClose = { site = null }) { url -> open(VideoItem(url, "", "", 0, -1, null, url.contains("/shorts/"))) }
                    } else Scaffold(bottomBar = {
                        // 3 أيقونات زي يوتيوب: الرئيسية، شورتس، أنا (بصورة الحساب)
                        val account by store.account.collectAsState()
                        NavigationBar {
                            NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(if (tab == 0) Icons.Filled.Home else Icons.Outlined.Home, null) }, label = { Text("الرئيسية") })
                            NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(if (tab == 1) Icons.Filled.Slideshow else Icons.Outlined.Slideshow, null) }, label = { Text("شورتس") })
                            NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Avatar(account?.photo, 26) }, label = { Text("أنا") })
                        }
                    }) { pad ->
                        Column(Modifier.padding(pad)) {
                            // لو فيه تحديث: يبان فوق في أي تاب، بنسبة التحميل
                            val up by eg.eldabaa.tube.update.Updater.state.collectAsState()
                            if (up is eg.eldabaa.tube.update.Updater.State.Available || up is eg.eldabaa.tube.update.Updater.State.Downloading || up is eg.eldabaa.tube.update.Updater.State.Ready)
                                Box(Modifier.padding(horizontal = 16.dp)) { UpdateRow() }
                            Box(Modifier.weight(1f)) {
                                when (tab) {
                                    0 -> HomeScreen(store, ::open, ::askVoice, voiceText, onSite = { site = it })
                                    1 -> ShortsScreen(store, controller) { list, i -> reel = list to i }
                                    else -> ProfileScreen(store, ::open, { channel = it }) { site = it }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        f.addListener({ controller = runCatching { f.get() }.getOrNull(); current?.let { if (controller?.currentMediaItem?.mediaId != it.url) play(it) } }, MoreExecutors.directExecutor())
    }

    override fun onResume() { super.onResume(); eg.eldabaa.tube.update.Updater.onForeground(this, true) }
    override fun onPause() { eg.eldabaa.tube.update.Updater.onForeground(this, false); super.onPause() }

    override fun onStop() {
        super.onStop()
        controller?.release(); controller = null  // الخدمة نفسها بتفضل شغالة في الخلفية
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (current != null && controller?.isPlaying == true) enterPip()
    }

    private fun handleIntent(i: Intent?) {
        // ملف صوت أو فيديو (مشاركة أو فتح): شيل الموسيقى منه
        val type = i?.type.orEmpty()
        if (i != null && (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_VIEW) && (type.startsWith("audio/") || type.startsWith("video/"))) {
            val uri = if (i.action == Intent.ACTION_SEND) androidx.core.content.IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java) else i.data
            if (uri != null) pureFile = eg.eldabaa.tube.net.HdDownload.enqueueFile(this, uri, type)
            return
        }
        val text = when (i?.action) {
            Intent.ACTION_SEND -> i.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> i.dataString
            else -> null
        } ?: return
        val link = VideoLinks.fromShareText(text) ?: return
        if (link.youtubeId == null) return
        pendingStartMs = link.startSec * 1000
        open(VideoItem(link.url, "", "", 0, -1, null, link.isShort))
    }

    private fun open(v: VideoItem) {
        current = v
        Store.get(this).watched(v)
        play(v)
    }

    /** بيبدأ فورًا بالصوت الأصلي: مفيش أي انتظار لشيل الموسيقى (قاعدة 18). */
    private fun play(v: VideoItem) {
        val c = controller ?: return
        val item = MediaItem.Builder().setMediaId(v.url)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(v.url)).build())
            .setMediaMetadata(MediaMetadata.Builder().setTitle(v.title).setArtist(v.channel).build())
            .build()
        c.setMediaItem(item, pendingStartMs); pendingStartMs = 0
        c.prepare(); c.play()
    }

    private fun setFull(on: Boolean) {
        fullscreen = on
        // ملء الشاشة على شكل الفيديو: طولي (شورت) يفضل طولي، عرضي يلف عرضي
        val vs = controller?.videoSize
        val tall = vs != null && vs.width > 0 && vs.height > vs.width
        requestedOrientation = when {
            !on -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            tall -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val ic = WindowCompat.getInsetsController(window, window.decorView)
        if (on) { ic.hide(WindowInsetsCompat.Type.systemBars()); ic.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        else ic.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun enterPip() {
        runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()) }
    }

    private fun askVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "قول اللي عايز تدوّر عليه")
        runCatching { voice.launch(i) }
    }
}
