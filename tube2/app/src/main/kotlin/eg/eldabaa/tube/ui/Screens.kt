package eg.eldabaa.tube.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eg.eldabaa.tube.BuildConfig
import eg.eldabaa.tube.R
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.launch

private val SUGGESTIONS = listOf("أناشيد من غير موسيقى", "قصايد", "صفير البلبل", "قصة شفيقة ومتولي", "حفني أحمد حسن", "ابتهالات")

/** شرايح التصنيفات فوق الرئيسية زي يوتيوب: الاسم اللي بيبان، والبحث اللي بيتعمل (فاضي = الكل). */
private val CATEGORIES = listOf(
    "الكل" to "",
    "أناشيد" to "أناشيد من غير موسيقى",
    "قصائد" to "قصائد",
    "بودكاست" to "بودكاست عربي",
    "طبخ" to "وصفات طبخ",
    "أطفال" to "أطفال تعليمي",
    "تعليمي" to "دروس تعليمية",
)

/** الرئيسية زي يوتيوب: شريط فوق باللوجو والاسم والبحث، شرايح تصنيفات، صف مواقع، وكروت كبيرة بصور حقيقية. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(store: Store, onOpen: (VideoItem) -> Unit, voice: () -> Unit, voiceText: String?, onSite: (SiteTile) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cat by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val history by store.searchHistory.collectAsState()
    val watched by store.watchHistory.collectAsState()
    var feed by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var nasheed by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    // «مقترح ليك»: اللي بعد آخر 3 فيديوهات اتفرجت عليها، بالدور ومن غير تكرار ولا اللي اتشاف
    LaunchedEffect(watched.take(3).map { it.url }) {
        val seeds = watched.take(3)
        if (seeds.isEmpty()) return@LaunchedEffect
        val lists = seeds.mapNotNull { runCatching { Extractor.load(it.url).related }.getOrNull() }
        val byUrl = lists.flatten().associateBy { it.url }
        feed = eg.eldabaa.tube.core.Feed.merge(lists.map { l -> l.map { it.url } }, watched.map { it.url }.toSet(), 40).mapNotNull { byUrl[it] }
    }
    // قسم «أناشيد وقصائد مقترحة»: بحث حقيقي أول ما الرئيسية تفتح
    LaunchedEffect(Unit) {
        nasheed = runCatching { Extractor.search("اناشيد") }
            .onFailure { android.util.Log.w("Home", "nasheed", it) }
            .getOrDefault(emptyList()).distinctBy { it.url }.take(15)
    }

    fun run(q: String, save: Boolean = true) {
        val t = q.trim(); if (t.isEmpty()) return
        query = t; if (save) store.searched(t); loading = true; error = null
        scope.launch {
            runCatching { Extractor.search(t) }
                .onSuccess { results = it.distinctBy { v -> v.url }; if (it.isEmpty()) error = "مفيش نتايج للبحث ده" }
                .onFailure { error = "البحث ما اشتغلش: اتأكد من النت وحاول تاني" ; android.util.Log.e("Home", "search", it) }
            loading = false
        }
    }
    fun home() { query = ""; results = emptyList(); error = null; cat = 0 }
    LaunchedEffect(voiceText) { voiceText?.let { cat = -1; run(it) } }

    Column(Modifier.fillMaxSize()) {
        // الشريط اللي فوق: اللوجو والاسم، وبحث، وبحث بالصوت
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(32.dp).clickable { home() })
            Text("الضبع تيوب", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp).weight(1f).testTag("appName"))
            IconButton(onClick = { runCatching { focus.requestFocus() } }) { Icon(Icons.Filled.Search, contentDescription = "بحث") }
            IconButton(onClick = voice) { Icon(Icons.Filled.Mic, contentDescription = "بحث بالصوت") }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).focusRequester(focus).testTag("search"),
            placeholder = { Text("دوّر على فيديو") }, singleLine = true, shape = RoundedCornerShape(24.dp),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { home() }) { Icon(Icons.Filled.Close, contentDescription = "امسح") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { cat = -1; run(query) }),
        )
        // شرايح التصنيفات: كل واحدة بتعمل بحث، و«الكل» بترجّع الرئيسية
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.fillMaxWidth().testTag("categories")) {
            itemsIndexed(CATEGORIES) { i, (label, q) ->
                FilterChip(
                    selected = cat == i,
                    onClick = { if (q.isEmpty()) home() else { cat = i; run(q, save = false) } },
                    label = { Text(label) }, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
        if (results.isNotEmpty()) {
            LazyColumn(Modifier.fillMaxSize().testTag("results")) { items(results, key = { it.url }) { v -> VideoCard(v) { onOpen(v) } } }
        } else if (!loading) {
            LazyColumn(Modifier.fillMaxSize().testTag("feed")) {
                item { SitesRow(onSite) }
                item { VideoShelf("أناشيد وقصائد مقترحة", nasheed, onOpen) }
                if (feed.isNotEmpty()) {
                    item { Text("مقترح ليك", fontSize = 17.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                    items(feed, key = { it.url }) { v -> VideoCard(v) { onOpen(v) } }
                } else {
                    item {
                        Column {
                            Text("اقتراحات", fontSize = 17.sp, modifier = Modifier.padding(horizontal = 12.dp))
                            FlowRow(Modifier.padding(8.dp)) {
                                SUGGESTIONS.forEach { s -> AssistChip(onClick = { cat = -1; run(s) }, label = { Text(s) }, modifier = Modifier.padding(4.dp)) }
                            }
                        }
                    }
                    if (history.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("سجل البحث", fontSize = 17.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { store.clearSearches() }) { Text("امسح السجل") }
                            }
                        }
                        items(history) { h -> TextButton(onClick = { cat = -1; run(h) }, modifier = Modifier.fillMaxWidth()) { Text(h, modifier = Modifier.fillMaxWidth()) } }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(store: Store, onOpen: (VideoItem) -> Unit) {
    val later by store.watchLater.collectAsState()
    val hist by store.watchHistory.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("شاهد لاحقًا (${later.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("اتفرجت عليه (${hist.size})") })
        }
        val list = if (tab == 0) later else hist
        if (list.isEmpty()) Text(if (tab == 0) "لسه مفيش فيديوهات محفوظة" else "لسه ما اتفرجتش على حاجة", modifier = Modifier.padding(16.dp))
        LazyColumn { items(list, key = { it.url }) { v -> VideoRow(v) { onOpen(v) } } }
        if (tab == 1 && hist.isNotEmpty()) TextButton(onClick = { store.clearHistory() }, modifier = Modifier.padding(8.dp)) { Text("امسح السجل") }
    }
}

@Composable
fun SettingsScreen() {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            val pure by eg.eldabaa.tube.pure.PureEngine.status.collectAsState()
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("شيل الموسيقى", fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(checked = pure.on, onCheckedChange = { eg.eldabaa.tube.pure.PureEngine.setEnabled(it) }, modifier = Modifier.testTag("pureSwitch"))
            }
        }
        item {
            val maxH by eg.eldabaa.tube.data.AppSettings.maxHeight.collectAsState()
            Text("الجودة", fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            Row {
                eg.eldabaa.tube.data.AppSettings.choices.forEach { h ->
                    FilterChip(selected = maxH == h, onClick = { eg.eldabaa.tube.data.AppSettings.setMaxHeight(h) },
                        label = { Text("${h}p") }, modifier = Modifier.padding(4.dp).testTag("q$h"))
                }
            }
        }
        item { Text("النسخة ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        item { UpdateRow() }
        // نسخة التجربة بس: تجربة شيل الموسيقى على فيديوهات يوتيوب حقيقية عشوائية من الموبايل نفسه
        if (BuildConfig.SELF_TEST) item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val running by eg.eldabaa.tube.pure.SelfTest.running.collectAsState()
            val lines by eg.eldabaa.tube.pure.SelfTest.lines.collectAsState()
            androidx.compose.foundation.layout.Column(Modifier.padding(vertical = 8.dp).testTag("selfTest")) {
                Button(onClick = { eg.eldabaa.tube.pure.SelfTest.run(ctx) }, enabled = !running) { Text(if (running) "التجربة شغالة" else "جرّب 10 فيديوهات يوتيوب حقيقية") }
                lines.forEach { Text(it, fontSize = 12.sp) }
            }
        }
    }
}

/** صف التحديث: يدوّر، ولو فيه نسخة أعلى ينزّلها بنسبة % ويثبّتها. */
@Composable
fun UpdateRow() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st by eg.eldabaa.tube.update.Updater.state.collectAsState()
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("update")) {
        when (val s = st) {
            is eg.eldabaa.tube.update.Updater.State.Idle -> TextButton(onClick = { eg.eldabaa.tube.update.Updater.check(ctx) }) { Text("دوّر على تحديث") }
            is eg.eldabaa.tube.update.Updater.State.Checking -> { Text("بيدوّر على تحديث"); LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is eg.eldabaa.tube.update.Updater.State.UpToDate -> Text("معاك أحدث نسخة")
            is eg.eldabaa.tube.update.Updater.State.Available -> Button(onClick = { eg.eldabaa.tube.update.Updater.download(ctx, s.u) }) { Text("نزّل النسخة ${s.u.name}") }
            is eg.eldabaa.tube.update.Updater.State.Downloading -> {
                Text("بينزّل النسخة ${s.u.name}: ${s.percent}%")
                LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
            is eg.eldabaa.tube.update.Updater.State.Ready -> Button(onClick = { eg.eldabaa.tube.update.Updater.install(ctx, s.file) }) { Text("ثبّت النسخة ${s.u.name}") }
            is eg.eldabaa.tube.update.Updater.State.Failed -> { Text(s.arabic, color = MaterialTheme.colorScheme.error); TextButton(onClick = { eg.eldabaa.tube.update.Updater.check(ctx) }) { Text("جرّب تاني") } }
        }
    }
}
