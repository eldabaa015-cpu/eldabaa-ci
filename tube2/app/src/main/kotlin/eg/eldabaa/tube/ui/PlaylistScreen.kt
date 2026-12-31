package eg.eldabaa.tube.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.player.UpNext

/** خانة اسم القايمة: نص غامق على خلفية فاتحة دايمًا عشان يبان (حتى فوق المشغّل الغامق). */
@Composable
private fun NameField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text("اسم القايمة") },
        textStyle = LocalTextStyle.current.copy(color = cs.onSurface, fontSize = 16.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = cs.onSurface, unfocusedTextColor = cs.onSurface,
            focusedContainerColor = cs.surface, unfocusedContainerColor = cs.surface,
            focusedLabelColor = cs.primary, unfocusedLabelColor = cs.onSurfaceVariant,
            cursorColor = cs.primary, focusedBorderColor = cs.primary, unfocusedBorderColor = cs.onSurfaceVariant,
        ),
        modifier = modifier.testTag("playlistName"),
    )
}

/** شيت «حفظ في قايمة»: كل القوايم بعلامة صح، وقايمة جديدة باسم ظاهر. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPlaylistSheet(store: Store, video: VideoItem, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val lists by store.playlists.collectAsState()
    var newName by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        contentColor = cs.onSurface,
        modifier = Modifier.testTag("saveSheet"),
    ) {
        Column(Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("حفظ في قايمة", color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(video.title, color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (lists.isEmpty()) Text("لسه مفيش قوايم. اعمل واحدة تحت.", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                lists.forEach { pl ->
                    val inIt = pl.videos.any { it.url == video.url }
                    val toggle = { if (inIt) store.removeFromPlaylist(pl.id, video.url) else store.addToPlaylist(pl.id, video) }
                    Row(Modifier.fillMaxWidth().clickable { toggle() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = inIt, onCheckedChange = { toggle() })
                        Text(pl.name, color = cs.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${pl.videos.size}", color = cs.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = cs.onSurfaceVariant.copy(alpha = 0.3f))
            Text("قايمة جديدة", color = cs.onSurface, fontSize = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                NameField(newName, { newName = it }, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(enabled = newName.isNotBlank(), onClick = {
                    val id = store.createPlaylist(newName)
                    if (id != null) {
                        store.addToPlaylist(id, video)
                        Toast.makeText(ctx, "اتحفظ في «${newName.trim()}»", Toast.LENGTH_SHORT).show()
                        newName = ""
                    }
                }, modifier = Modifier.testTag("createPlaylist")) { Text("اعمل") }
            }
        }
    }
}

/** صفحة القوايم: كل القايمات، ولما تفتح واحدة تشوف فيديوهاتها وتشغّلها بالترتيب. */
@Composable
fun PlaylistScreen(store: Store, onOpen: (VideoItem) -> Unit) {
    val lists by store.playlists.collectAsState()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<Pair<String?, String>?>(null) } // (id أو null لقايمة جديدة، الاسم)
    var confirmDelete by remember { mutableStateOf<Store.Playlist?>(null) }
    val cs = MaterialTheme.colorScheme
    val opened = lists.firstOrNull { it.id == openId }
    androidx.activity.compose.BackHandler(enabled = opened != null) { openId = null }

    Column(Modifier.fillMaxSize().background(cs.background).testTag("playlists")) {
        if (opened == null) {
            Button(onClick = { dialog = null to "" }, modifier = Modifier.padding(16.dp, 8.dp).testTag("newPlaylist")) { Text("قايمة جديدة") }
            if (lists.isEmpty()) Text("لسه مفيش قوايم. من المشغّل دوس «حفظ في قايمة» أو اعمل واحدة من هنا.",
                color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(lists, key = { it.id }) { pl ->
                    ListItem(
                        headlineContent = { Text(pl.name, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("${pl.videos.size} فيديو", color = cs.onSurfaceVariant) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { dialog = pl.id to pl.name }) { Icon(Icons.Filled.Edit, contentDescription = "غيّر الاسم", tint = cs.onSurfaceVariant) }
                                IconButton(onClick = { confirmDelete = pl }) { Icon(Icons.Filled.Delete, contentDescription = "امسح القايمة", tint = cs.onSurfaceVariant) }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = cs.surface),
                        modifier = Modifier.clickable { openId = pl.id },
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { openId = null }) { Text("كل القوايم") }
                Text(opened.name, color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("playlistTitle"))
            }
            if (opened.videos.isEmpty()) Text("القايمة فاضية. من المشغّل دوس «حفظ في قايمة».", color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else Button(onClick = {
                // تشغيل بالترتيب: الأول يشتغل والباقي يتحط في «التالي»
                UpNext.clear(); opened.videos.drop(1).forEach { UpNext.add(it) }; onOpen(opened.videos.first())
            }, modifier = Modifier.padding(16.dp, 4.dp).testTag("playAll")) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("شغّل الكل")
            }
            LazyColumn(Modifier.weight(1f)) {
                items(opened.videos, key = { it.url }) { v ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { VideoRow(v) { onOpen(v) } }
                        IconButton(onClick = { store.removeFromPlaylist(opened.id, v.url) }) {
                            Icon(Icons.Filled.Close, contentDescription = "شيل من القايمة", tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    dialog?.let { (id, initial) ->
        var name by remember(id) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = cs.surface,
            title = { Text(if (id == null) "قايمة جديدة" else "غيّر اسم القايمة", color = cs.onSurface) },
            text = { NameField(name, { name = it }, Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    if (id == null) store.createPlaylist(name) else store.renamePlaylist(id, name)
                    dialog = null
                }) { Text(if (id == null) "اعمل" else "احفظ") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("إلغاء") } },
        )
    }
    confirmDelete?.let { pl ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = cs.surface,
            title = { Text("تمسح «${pl.name}»؟", color = cs.onSurface) },
            text = { Text("القايمة هتتمسح، والفيديوهات نفسها مش هتتأثر.", color = cs.onSurfaceVariant) },
            confirmButton = { TextButton(onClick = { store.deletePlaylist(pl.id); if (openId == pl.id) openId = null; confirmDelete = null }) { Text("امسح") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("إلغاء") } },
        )
    }
}
