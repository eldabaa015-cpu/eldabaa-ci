package eg.eldabaa.tube.ui

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.HdDownload
import eg.eldabaa.tube.net.Playable
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.pure.PureEngine
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.launch

/** المشغّل غامق دايمًا. التحكم كله على الفيديو ومرة واحدة، وبيختفي بعد 3 ثواني. */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    controller: MediaController?,
    video: VideoItem,
    store: Store,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    onOpen: (VideoItem) -> Unit,
    onPip: () -> Unit,
    onChannel: (String) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var details by remember(video.url) { mutableStateOf<Playable?>(null) }
    var error by remember(video.url) { mutableStateOf<String?>(null) }
    var later by remember(video.url) { mutableStateOf(store.isLater(video.url)) }
    var ended by remember(video.url) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var scale by remember(video.url) { mutableFloatStateOf(1f) }
    var panX by remember(video.url) { mutableFloatStateOf(0f) }
    var panY by remember(video.url) { mutableFloatStateOf(0f) }
    val pure by PureEngine.status.collectAsState()
    val downloads by HdDownload.progress.collectAsState()
    val dlPercent = downloads[video.url]
    var dlMenu by remember { mutableStateOf(false) }

    LaunchedEffect(video.url) {
        runCatching { Extractor.load(video.url) }.onSuccess { p ->
            details = p
            // فيديو اتفتح من مشاركة (من غير عنوان): نكمّل بياناته في السجل بدل سطر فاضي
            if (video.title.isBlank()) store.watched(video.copy(title = p.title, channel = p.channel, durationSec = p.durationSec, thumb = p.thumb))
        }
            .onFailure { android.util.Log.e("Player", "details", it) }
    }
    DisposableEffect(controller) {
        val l = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) { error = arabicError(e) }
            override fun onPlaybackStateChanged(s: Int) {
                if (s == Player.STATE_READY) { error = null; ended = false }
                if (s == Player.STATE_ENDED) ended = true
            }
        }
        controller?.addListener(l)
        onDispose { controller?.removeListener(l) }
    }

    Column(Modifier.fillMaxSize().background(TubeColors.PlayerBg)) {
        Box((if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f)).clipToBounds()) {
            AndroidView(
                modifier = Modifier.fillMaxSize().testTag("player")
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = panX, translationY = panY),
                factory = { c ->
                    PlayerView(c).apply {
                        setShowNextButton(true); setShowPreviousButton(true)
                        controllerShowTimeoutMs = 3000
                        controllerAutoShow = true
                        setFullscreenButtonClickListener { onFullscreen(it) }
                        setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v ->
                            controlsVisible = v == android.view.View.VISIBLE
                        })
                        playerView = this
                    }
                },
                update = { it.player = controller },
            )
            // لما التحكم مخفي، الإيماءات شغالة. لما ظاهر، الزراير بتاخد اللمس.
            if (!controlsVisible && !ended) {
                VideoGestures(
                    controller = controller,
                    onSwipe = if (video.isShort || (details?.durationSec ?: 0L) in 1L..61L) { up ->
                        // الشورتس: لفوق = اللي بعده، لتحت = اللي قبله
                        if (up) (details?.related?.firstOrNull { it.isShort } ?: details?.related?.firstOrNull())?.let(onOpen)
                        else store.watchHistory.value.getOrNull(1)?.let(onOpen)
                    } else null,
                    onSingleTap = { playerView?.showController() },
                    scale = scale,
                    onTransform = { z, x, y ->
                        scale = (scale * z).coerceIn(1f, 4f)
                        if (scale > 1f) { panX += x; panY += y } else { panX = 0f; panY = 0f }
                    },
                )
            }
            if (ended) {
                val next = details?.related?.firstOrNull()
                EndChoices(
                    hasNext = next != null,
                    onNext = { next?.let(onOpen) },
                    onReplay = { ended = false; controller?.seekTo(0); controller?.play() },
                    onStop = { ended = false; controller?.pause() },
                )
            }
            error?.let { msg ->
                Column(Modifier.align(androidx.compose.ui.Alignment.Center).background(Color(0xCC000000)).padding(16.dp)) {
                    Text(msg, color = Color.White)
                    TextButton(onClick = { error = null; controller?.prepare(); controller?.play() }) { Text("حاول تاني") }
                }
            }
        }
        if (fullscreen) return@Column
        Text(details?.title ?: video.title, color = Color.White, fontSize = 17.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp, 10.dp, 12.dp, 2.dp))
        Text(listOf(details?.channel ?: video.channel, Fmt.duration(details?.durationSec ?: video.durationSec)).filter { it.isNotBlank() }.joinToString(" • "),
            color = Color(0xFFB8C4C2), fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 12.dp).testTag("channelLink")
                .clickable(enabled = details?.channelUrl != null) { details?.channelUrl?.let(onChannel) })
        Row(Modifier.padding(8.dp).horizontalScroll(rememberScrollState())) {
            // شيل الموسيقى: الفيديو شغال بصوته، والنقي بيدخل لوحده أول ما يجهز (من غير وقفة)
            val pureText = when {
                !pure.on -> "شيل الموسيقى"
                pure.error != null -> "شيل الموسيقى (وقف)"
                pure.working -> "الموسيقى بتتشال ${pure.percent}%"
                pure.percent >= 100 -> "الموسيقى متشالة"
                else -> "شيل الموسيقى شغال"
            }
            val pureColors = if (pure.on) ButtonDefaults.buttonColors(containerColor = TubeColors.TurquoiseDark) else ButtonDefaults.outlinedButtonColors()
            OutlinedButton(onClick = { PureEngine.setEnabled(!pure.on) }, colors = pureColors,
                modifier = Modifier.padding(4.dp).testTag("pureToggle")) { Text(pureText, color = Color.White) }
            OutlinedButton(onClick = { store.toggleLater(video); later = store.isLater(video.url) }, modifier = Modifier.padding(4.dp)) {
                Text(if (later) "محفوظ لاحقًا" else "شاهد لاحقًا", color = Color.White)
            }
            Box {
                OutlinedButton(onClick = { if (dlPercent == null) dlMenu = true }, modifier = Modifier.padding(4.dp).testTag("download")) {
                    Text(dlPercent?.let { "بيتحمل $it%" } ?: "تحميل", color = Color.White)
                }
                // زي سناب تيوب: فيديو أو صوت بس، ولو الموسيقى اتشالت: من غير موسيقى كمان
                DropdownMenu(expanded = dlMenu, onDismissRequest = { dlMenu = false }) {
                    val pureTrack = PureEngine.completeFor(video.url)
                    HdDownload.Kind.entries.forEach { kind ->
                        val needsPure = kind == HdDownload.Kind.VIDEO_PURE || kind == HdDownload.Kind.AUDIO_PURE
                        DropdownMenuItem(
                            text = { Text(if (needsPure && pureTrack == null) "${kind.label} (شغّل «شيل الموسيقى» الأول)" else kind.label) },
                            enabled = !needsPure || pureTrack != null,
                            modifier = Modifier.testTag("dl_${kind.name}"),
                            onClick = {
                                dlMenu = false
                                scope.launch {
                                    val p = details ?: runCatching { Extractor.load(video.url) }.getOrNull()
                                    if (p == null) { Toast.makeText(ctx, "التحميل مش متاح للفيديو ده", Toast.LENGTH_LONG).show(); return@launch }
                                    val v = p.dlVideoUrl ?: p.muxedUrl; val a = p.dlAudioUrl ?: p.audioUrl
                                    val needVideo = kind == HdDownload.Kind.VIDEO || kind == HdDownload.Kind.VIDEO_PURE
                                    if ((needVideo && v == null) || (kind == HdDownload.Kind.AUDIO && a == null)) {
                                        Toast.makeText(ctx, "التحميل مش متاح للفيديو ده", Toast.LENGTH_LONG).show(); return@launch
                                    }
                                    if (kind == HdDownload.Kind.VIDEO && p.dlVideoUrl == null) { enqueueDownload(ctx, p.muxedUrl!!, p.title); return@launch }
                                    HdDownload.enqueue(ctx, video.url, kind, v, a, p.title, if (p.dlVideoUrl != null) p.dlHeight else 360, pureTrack)
                                    Toast.makeText(ctx, "التحميل بدأ: ${kind.label}", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }
            OutlinedButton(onClick = onPip, modifier = Modifier.padding(4.dp)) { Text("نافذة صغيرة", color = Color.White) }
        }
        pure.error?.let { Text(it, color = Color(0xFFFFB4A9), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp)) }
        Text("التالي", color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 12.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(details?.related.orEmpty(), key = { it.url }) { v -> VideoRow(v, dark = true) { onOpen(v) } }
        }
    }
}

fun arabicError(e: PlaybackException): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "النت فصل. أول ما يرجع دوس «حاول تاني»."
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "يوتيوب رفض الرابط. دوس «حاول تاني» وهنجيب رابط جديد."
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "التليفون مش قادر يشغّل الجودة دي."
    else -> "الفيديو ما اشتغلش (${e.errorCodeName}). دوس «حاول تاني»."
}

private fun enqueueDownload(ctx: Context, url: String, title: String) {
    val safe = title.replace(Regex("""[\\/:*?"<>|]"""), " ").take(80).trim().ifEmpty { "فيديو" }
    val req = DownloadManager.Request(Uri.parse(url))
        .setTitle(title)
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "EldabaaTube/$safe.mp4")
    (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
    Toast.makeText(ctx, "التحميل بدأ، هتلاقيه في التنزيلات", Toast.LENGTH_SHORT).show()
}
