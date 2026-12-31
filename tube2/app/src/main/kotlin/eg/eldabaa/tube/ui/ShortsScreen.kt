package eg.eldabaa.tube.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem

/** الشورتس زي يوتيوب: شبكة عمودين صور طولية، والدوسة بتفتح ريل ملء الشاشة بالسحب لفوق ولتحت. */
@Composable
fun ShortsScreen(store: Store, controller: MediaController?, onReel: (List<VideoItem>, Int) -> Unit) {
    val hist by store.watchHistory.collectAsState()
    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val seeds = hist.take(3).map { it.title.split(" ").take(3).joinToString(" ") }.filter { it.isNotBlank() }
        items = Extractor.shorts(seeds + listOf("اناشيد", "مضحك", "طبخ", "معلومات"))
        loading = false
    }
    Box(Modifier.fillMaxSize().testTag("shorts")) {
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        if (!loading && items.isEmpty()) Text("الشورتس ما اتحملتش. اتأكد من النت وارجع للصفحة دي تاني.", modifier = Modifier.padding(20.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(6.dp), modifier = Modifier.fillMaxSize()) {
            items(items, key = { it.url }) { v ->
                val idx = items.indexOf(v)
                Box(Modifier.padding(4.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF111111))
                    .clickable { onReel(items, idx) }.semantics { contentDescription = v.title }) {
                    AsyncImage(v.thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x88000000)).padding(8.dp)) {
                        Text(v.title, color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val views = Fmt.views(v.views)
                        if (views.isNotEmpty()) Text(views, color = Color(0xFFDDDDDD), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/** ريل ملء الشاشة: كل سحبة لفوق = الشورت اللي بعده، والصوت والصورة على نفس المشغّل (وشيل الموسيقى شغال لو مفعّل). */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortsReel(items: List<VideoItem>, start: Int, controller: MediaController?, onClose: () -> Unit, onChannel: (VideoItem) -> Unit) {
    val pager = rememberPagerState(initialPage = start) { items.size }
    LaunchedEffect(pager.currentPage, controller) {
        val v = items.getOrNull(pager.currentPage) ?: return@LaunchedEffect
        val c = controller ?: return@LaunchedEffect
        c.setMediaItem(MediaItem.Builder().setMediaId(v.url).setRequestMetadata(
            MediaItem.RequestMetadata.Builder().setMediaUri(android.net.Uri.parse(v.url)).build()).build())
        c.repeatMode = Player.REPEAT_MODE_ONE
        c.prepare(); c.play()
    }
    DisposableEffect(Unit) { onDispose { controller?.repeatMode = Player.REPEAT_MODE_OFF } }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize().background(Color.Black).testTag("reel")) { page ->
        val v = items[page]
        Box(Modifier.fillMaxSize()) {
            if (page == pager.currentPage) {
                AndroidView(factory = { c -> PlayerView(c).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM } },
                    update = { it.player = controller }, modifier = Modifier.fillMaxSize()
                        .clickable { controller?.let { c -> if (c.isPlaying) c.pause() else c.play() } })
            } else {
                AsyncImage(v.thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 32.dp)) {
                Text(v.channel, color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable { onChannel(v) })
                Text(v.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) { Text("رجوع", color = Color.White) }
        }
    }
}
