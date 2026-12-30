package eg.eldabaa.tube.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** الاشتراكات زي يوتيوب: صف القنوات فوق، وتحته أحدث فيديوهات القنوات كلها بالدور. */
@Composable
fun SubscriptionsScreen(store: Store, onOpen: (VideoItem) -> Unit, onChannel: (String) -> Unit) {
    val subs by store.subscriptions.collectAsState()
    var feed by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(subs.map { it.url }) {
        if (subs.isEmpty()) { feed = emptyList(); return@LaunchedEffect }
        loading = true
        val lists = coroutineScope {
            subs.take(30).map { c -> async { runCatching { Extractor.channelCached(c.url).videos.take(8) }.getOrDefault(emptyList()) } }.awaitAll()
        }
        val byUrl = lists.flatten().associateBy { it.url }
        feed = eg.eldabaa.tube.core.Feed.merge(lists.map { l -> l.map { it.url } }, emptySet(), 120).mapNotNull { byUrl[it] }
        loading = false
    }
    Column(Modifier.fillMaxSize().testTag("subscriptions")) {
        if (subs.isEmpty()) {
            Text("لسه ما اشتركتش في قنوات. افتح أي فيديو، دوس على اسم القناة، واضغط «اشترك».",
                fontSize = 16.sp, modifier = Modifier.padding(20.dp))
            return@Column
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) {
            items(subs, key = { it.url }) { c ->
                Column(Modifier.width(76.dp).padding(6.dp).clickable { onChannel(c.url) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(c.avatar, null, Modifier.size(56.dp).clip(CircleShape))
                    Text(c.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) { items(feed, key = { it.url }) { v -> VideoRow(v) { onOpen(v) } } }
    }
}
