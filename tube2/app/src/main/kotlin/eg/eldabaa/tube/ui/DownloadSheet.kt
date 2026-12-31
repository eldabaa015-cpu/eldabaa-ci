package eg.eldabaa.tube.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eg.eldabaa.tube.net.HdDownload
import eg.eldabaa.tube.net.Playable

/** اختيار واحد في شيت التحميل. */
data class DlChoice(val kind: HdDownload.Kind, val height: Int, val videoUrl: String?, val bytes: Long, val label: String)

fun Long.mb(): String = if (this <= 0) "" else "%.1f ميجا".format(this / 1_048_576.0)

/** نفس ترتيب سناب تيوب بخلفية بيضا: الصوت واختياراته فوق، والفيديو بجوداته تحت، والحجم قبل الدوس، وزرار «تحميل» باين دايمًا. */
fun choices(p: Playable, pureReady: Boolean): List<Pair<String, List<DlChoice>>> {
    val a = p.dlAudioBytes
    val audio = listOf(
        DlChoice(HdDownload.Kind.AUDIO, 0, null, a, "صوت M4A"),
        DlChoice(HdDownload.Kind.AUDIO_PURE, 0, null, if (a > 0) a else -1, if (pureReady) "صوت من غير موسيقى ومن غير سكتات طويلة" else "صوت من غير موسيقى (شغّل «شيل الموسيقى» الأول)"),
    )
    val vids = p.dlVideos.flatMap { o ->
        val total = if (o.bytes > 0 && a > 0) o.bytes + a else -1
        listOf(
            DlChoice(HdDownload.Kind.VIDEO, o.height, o.url, total, "فيديو ${o.height}p"),
            DlChoice(HdDownload.Kind.VIDEO_PURE, o.height, o.url, total, "فيديو ${o.height}p من غير موسيقى"),
        )
    }
    return listOf("موسيقى وصوت" to audio, "فيديو" to vids)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSheet(p: Playable, pureReady: Boolean, onDismiss: () -> Unit, onDownload: (DlChoice) -> Unit) {
    val groups = remember(p, pureReady) { choices(p, pureReady) }
    var picked by remember { mutableStateOf(groups.last().second.firstOrNull { it.kind == HdDownload.Kind.VIDEO } ?: groups.first().second.first()) }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("dlSheet")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(p.title, fontSize = 15.sp, maxLines = 2)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                groups.forEach { (title, list) ->
                    Text(title, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    list.forEach { c ->
                        val ok = (c.kind != HdDownload.Kind.VIDEO_PURE && c.kind != HdDownload.Kind.AUDIO_PURE) || pureReady
                        Row(Modifier.fillMaxWidth().clickable(enabled = ok) { picked = c }.padding(vertical = 6.dp).testTag("dl_${c.kind.name}_${c.height}"),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = picked == c, onClick = { picked = c }, enabled = ok)
                            Text(c.label, modifier = Modifier.weight(1f), color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(c.bytes.mb(), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Button(onClick = { onDownload(picked); onDismiss() }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("dlGo")) {
                Text("تحميل" + picked.bytes.mb().let { if (it.isEmpty()) "" else " ($it)" })
            }
        }
    }
}
