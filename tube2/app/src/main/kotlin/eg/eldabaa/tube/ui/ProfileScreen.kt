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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.launch

/** صفحة «أنا» زي يوتيوب: الحساب فوق، وتحته السجل والقوايم والتحميلات والاشتراكات والإعدادات. */
@Composable
fun ProfileScreen(store: Store, onOpen: (VideoItem) -> Unit, onChannel: (String) -> Unit, onSite: (SiteTile) -> Unit) {
    var page by rememberSaveable { mutableStateOf("") }
    androidx.activity.compose.BackHandler(enabled = page.isNotEmpty()) { page = "" }
    when (page) {
        "subs" -> { SubPage("الاشتراكات", { page = "" }) { SubscriptionsScreen(store, onOpen, onChannel) }; return }
        "library" -> { SubPage("السجل وشاهد لاحقًا", { page = "" }) { LibraryScreen(store, onOpen) }; return }
        "settings" -> { SubPage("الإعدادات", { page = "" }) { SettingsScreen() }; return }
        "downloads" -> { SubPage("التحميلات", { page = "" }) { DownloadsScreen() }; return }
        "sites" -> { SubPage("المواقع", { page = "" }) { SitesGrid(onSite) }; return }
        "playlists" -> { SubPage("القوايم", { page = "" }) { PlaylistScreen(store, onOpen) }; return }
    }
    val hist by store.watchHistory.collectAsState()
    val subs by store.subscriptions.collectAsState()
    val playlists by store.playlists.collectAsState()
    val account by store.account.collectAsState()
    val link = rememberAccountLink(store)
    LazyColumn(Modifier.fillMaxSize().testTag("profile")) {
        item {
            // هيدر الحساب في النص: الصورة، وتحتها الاسم وعدد الاشتراكات
            Column(Modifier.fillMaxWidth().padding(16.dp).testTag("accountHeader"), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(account?.photo, 80)
                Text(account?.name ?: "حسابك", fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp).testTag("accountName"))
                account?.handle?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("accountHandle")) }
                Text("${subs.size} اشتراك", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (account == null || link.busy) {
                    Button(onClick = link.start, enabled = !link.busy, modifier = Modifier.padding(top = 10.dp).testTag("linkAccount")) {
                        Text(if (link.busy) "بيربط الحساب" else "اربط حساب يوتيوب")
                    }
                }
            }
            if (link.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp, 8.dp))
            link.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp, 4.dp).testTag("accountError")) }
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
        // الترتيب زي ما عمرو قال: الاشتراكات، التحميلات، المكتبة، المواقع، الإعدادات
        item { MenuRow(Icons.Filled.Subscriptions, "الاشتراكات (${subs.size})") { page = "subs" } }
        item { MenuRow(Icons.Filled.Download, "التحميلات") { page = "downloads" } }
        item { MenuRow(Icons.Filled.VideoLibrary, "المكتبة: السجل وشاهد لاحقًا") { page = "library" } }
        item { MenuRow(Icons.Filled.Bookmarks, "القوايم (${playlists.size})") { page = "playlists" } }
        item { MenuRow(Icons.Filled.Apps, "المواقع") { page = "sites" } }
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

/**
 * التحميلات: اللي شغال دلوقتي بنسبته (بيكمّل في الخلفية حتى لو خرجت من التطبيق)، وتحتها كل الملفات اللي خلصت
 * في التنزيلات/EldabaaTube، والدوسة على أي ملف تفتحه.
 */
@Composable
fun DownloadsScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prog by eg.eldabaa.tube.net.HdDownload.progress.collectAsState()
    val names by eg.eldabaa.tube.net.HdDownload.names.collectAsState()
    val doneCount by eg.eldabaa.tube.net.HdDownload.done.collectAsState()
    val files by produceState(emptyList<eg.eldabaa.tube.net.HdDownload.DoneFile>(), doneCount) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { eg.eldabaa.tube.net.HdDownload.finished(ctx) }
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp).testTag("downloads")) {
        item { DownloadCount() }
        if (prog.isEmpty()) item { Text("مفيش تحميل شغال دلوقتي.", modifier = Modifier.padding(vertical = 4.dp)) }
        items(prog.entries.toList(), key = { it.key }) { (k, pc) ->
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(names[k] ?: "فيديو", maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { pc / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Text("$pc%", fontSize = 12.sp)
            }
        }
        item { Text("اللي اتحمل (${files.size})", fontSize = 16.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)) }
        if (files.isEmpty()) item { Text("لسه مفيش ملفات اتحملت.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(files, key = { "done:" + it.uri }) { f ->
            ListItem(
                headlineContent = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text((if (f.mime.startsWith("video/")) "فيديو" else "صوت") + f.size.mb().let { if (it.isEmpty()) "" else " · $it" }, fontSize = 12.sp) },
                leadingContent = { Icon(if (f.mime.startsWith("video/")) Icons.Filled.Movie else Icons.Filled.MusicNote, null) },
                modifier = Modifier.testTag("doneFile").clickable {
                    val i = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(f.uri, f.mime)
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(i) }.onFailure {
                        android.widget.Toast.makeText(ctx, "مفيش برنامج على الموبايل يفتح الملف ده", android.widget.Toast.LENGTH_LONG).show()
                    }
                })
        }
    }
}

class AccountLink(val busy: Boolean, val error: String?, val start: () -> Unit)

/** ربط الحساب: الاسم والصورة يبانوا أول ما جوجل يرد، والاشتراكات بتتضاف وهي بتيجي، وكله محفوظ. */
@Composable
fun rememberAccountLink(store: Store): AccountLink {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val act = ctx as? android.app.Activity
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    fun fetch(token: String) = scope.launch {
        val r = runCatching {
            kotlinx.coroutines.withTimeout(90_000) {
                eg.eldabaa.tube.net.YouTubeApi.load(token) { me ->
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        store.setAccount(Store.Account(me.name, me.avatar.ifBlank { null }, me.handle))
                        store.importSubs(me.subs.map { Store.Channel("https://www.youtube.com/channel/" + it.channelId, it.title, it.avatar.ifBlank { null }) })
                    }
                }
            }
        }
        busy = false
        error = r.exceptionOrNull()?.let { eg.eldabaa.tube.account.GoogleAccount.failOf(it).arabic }
    }
    fun finish(step: eg.eldabaa.tube.account.GoogleAccount.Step) = when (step) {
        is eg.eldabaa.tube.account.GoogleAccount.Step.Ready -> { fetch(step.token); Unit }
        is eg.eldabaa.tube.account.GoogleAccount.Step.Failed -> { busy = false; error = step.arabic }
        is eg.eldabaa.tube.account.GoogleAccount.Step.Consent -> { busy = false; error = eg.eldabaa.tube.account.GoogleAccount.arabicOf("E_NO_CONSENT_UI") }
    }
    val consent = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (act == null) { busy = false; return@rememberLauncherForActivityResult }
        finish(eg.eldabaa.tube.account.GoogleAccount.consentResult(act, if (r.resultCode == android.app.Activity.RESULT_OK) r.data else null, chosen))
    }
    return AccountLink(busy, error) {
        if (act != null && !busy) {
            busy = true; error = null
            scope.launch {
                val acc = eg.eldabaa.tube.account.GoogleAccount.pick(ctx)
                val a = acc.getOrNull()
                if (a == null) { busy = false; error = eg.eldabaa.tube.account.GoogleAccount.failOf(acc.exceptionOrNull()!!).arabic; return@launch }
                chosen = a
                when (val st = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { eg.eldabaa.tube.account.GoogleAccount.authorize(act, a) }) {
                    is eg.eldabaa.tube.account.GoogleAccount.Step.Consent -> runCatching {
                        consent.launch(androidx.activity.result.IntentSenderRequest.Builder(st.pi.intentSender).build())
                    }.onFailure { busy = false; error = eg.eldabaa.tube.account.GoogleAccount.arabicOf("E_NO_CONSENT_UI") }
                    else -> finish(st)
                }
            }
        }
    }
}
