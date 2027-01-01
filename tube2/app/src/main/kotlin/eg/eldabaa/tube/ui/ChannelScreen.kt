package eg.eldabaa.tube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import eg.eldabaa.tube.net.ChannelPage
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.core.sortByViews

/** صفحة القناة: صورة واسم وعدد المشتركين، وتبويب فيديوهات وشورتس، وفرز الأحدث / الأكثر مشاهدة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(url: String, store: eg.eldabaa.tube.data.Store, onOpen: (VideoItem) -> Unit, onClose: () -> Unit) {
    val subsList by store.subscriptions.collectAsState()
    val subscribed = subsList.any { it.url == url }
    var page by remember(url) { mutableStateOf<ChannelPage?>(null) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    var tab by remember(url) { mutableIntStateOf(0) }
    var popular by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        runCatching { Extractor.channelCached(url) }.onSuccess { page = it }
            .onFailure { error = "القناة ما فتحتش. اتأكد من النت وحاول تاني"; android.util.Log.e("Channel", url, it) }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("channel")) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("رجوع") }
            page?.avatar?.let { AsyncImage(it, null, Modifier.size(48.dp).clip(CircleShape)) }
            Column(Modifier.padding(horizontal = 10.dp)) {
                Text(page?.name ?: "", fontSize = 18.sp)
                page?.subscribers?.takeIf { it >= 0 }?.let { Text("${Fmt.count(it)} مشترك", fontSize = 13.sp) }
            }
            Spacer(Modifier.weight(1f))
            page?.let { p ->
                if (subscribed) OutlinedButton(onClick = { store.toggleSubscribe(p.url, p.name, p.avatar) }, modifier = Modifier.testTag("subscribe")) { Text("مشترك") }
                else Button(onClick = { store.toggleSubscribe(p.url, p.name, p.avatar) }, modifier = Modifier.testTag("subscribe")) { Text("اشترك") }
            }
        }
        error?.let { Text(it, modifier = Modifier.padding(16.dp)) }
        val p = page
        if (p == null && error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (p != null) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("الفيديوهات (${p.videos.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("شورتس (${p.shorts.size})") })
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !popular, onClick = { popular = false }, label = { Text("الأحدث") }, modifier = Modifier.testTag("sortNewest"))
                FilterChip(selected = popular, onClick = { popular = true }, label = { Text("الأكثر مشاهدة") }, modifier = Modifier.testTag("sortPopular"))
            }
            val base = if (tab == 0) p.videos else p.shorts
            // الأحدث = ترتيب يوتيوب نفسه؛ الأكثر مشاهدة = من الكبير للصغير
            val shown = remember(base, popular) { if (popular) sortByViews(base.distinctBy { it.url }) { it.views } else base.distinctBy { it.url } }
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.url }) { v -> VideoRow(v) { onOpen(v) } }
            }
        }
    }
}
