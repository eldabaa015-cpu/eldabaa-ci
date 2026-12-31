package eg.eldabaa.tube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.VideoItem

/** صفحة «أنا» زي يوتيوب: الحساب فوق، وتحته السجل والقوايم والتحميلات والاشتراكات والإعدادات. */
@Composable
fun ProfileScreen(store: Store, onOpen: (VideoItem) -> Unit, onChannel: (String) -> Unit, onSite: (SiteTile) -> Unit) {
    var page by rememberSaveable { mutableStateOf("") }
    androidx.activity.compose.BackHandler(enabled = page.isNotEmpty()) { page = "" }
    when (page) {
        "subs" -> { SubPage("الاشتراكات", { page = "" }) { SubscriptionsScreen(store, onOpen, onChannel) }; return }
        "library" -> { SubPage("السجل وشاهد لاحقًا", { page = "" }) { LibraryScreen(store, onOpen) }; return }
        "settings" -> { SubPage("الإعدادات", { page = "" }) { SettingsScreen(onSite) }; return }
    }
    val hist by store.watchHistory.collectAsState()
    val subs by store.subscriptions.collectAsState()
    val account by store.account.collectAsState()
    LazyColumn(Modifier.fillMaxSize().testTag("profile")) {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(account?.photo, 64)
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Text(account?.name ?: "حسابك", fontSize = 20.sp)
                    Text(account?.handle ?: "${subs.size} اشتراك", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (hist.isNotEmpty()) {
            item { Header("السجل") { page = "library" } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(hist.take(15), key = { it.url }) { v ->
                        Column(Modifier.width(150.dp).padding(4.dp).clickable { onOpen(v) }) {
                            AsyncImage(v.thumb, null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(TubeColors.Mint))
                            Text(v.title, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item { MenuRow(Icons.Filled.Subscriptions, "الاشتراكات (${subs.size})") { page = "subs" } }
        item { MenuRow(Icons.Filled.WatchLater, "شاهد لاحقًا والسجل") { page = "library" } }
        item { MenuRow(Icons.Filled.Download, "التحميلات: التنزيلات/EldabaaTube") { } }
        item { MenuRow(Icons.Filled.Settings, "الإعدادات") { page = "settings" } }
    }
}

@Composable
fun Avatar(url: String?, size: Int) {
    if (url != null) AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp).clip(CircleShape))
    else Box(Modifier.size(size.dp).clip(CircleShape).background(TubeColors.Turquoise), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Person, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size((size * 0.6).dp))
    }
}

@Composable
private fun Header(title: String, onAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAll) { Text("عرض الكل") }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(text) }, leadingContent = { Icon(icon, null) }, modifier = Modifier.clickable(onClick = onClick))
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع") }
            Text(title, fontSize = 18.sp)
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
