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
import eg.eldabaa.tube.pure.PureEngine

/** اختيار واحد في شيت التحميل. format = الصيغة بالعربي، approx = الحجم تقريبي (الصوت النقي بيتعمل وقت التحميل). */
data class DlChoice(val kind: HdDownload.Kind, val height: Int, val videoUrl: String?, val bytes: Long, val label: String, val format: String = "", val approx: Boolean = false)

fun Long.mb(): String = if (this <= 0) "" else "%.1f ميجا".format(this / 1_048_576.0)

/** الصيغة والحجم جنب كل اختيار (بالعربي): «إم فور إيه · 3.2 ميجا». */
fun DlChoice.sizeText(): String = listOf(format, bytes.mb().let { if (it.isNotEmpty() && approx) "حوالي $it" else it }).filter { it.isNotEmpty() }.joinToString(" · ")

private const val M4A = "إم فور إيه"
private const val MP4 = "إم بي فور"
/** الصوت النقي بيتحفظ إيه إيه سي 160 كيلوبت: 20 ألف بايت في الثانية تقريبًا. */
private const val PURE_BYTES_PER_SEC = 20_000L

/** نفس ترتيب سناب تيوب بخلفية بيضا: الصوت واختياراته فوق، والفيديو بجوداته تحت، والصيغة والحجم قبل الدوس، وزرار «تحميل» باين دايمًا. */
fun choices(p: Playable, pureReady: Boolean): List<Pair<String, List<DlChoice>>> {
    val a = p.dlAudioBytes
    val pureA = if (p.durationSec > 0) p.durationSec * PURE_BYTES_PER_SEC else -1
    val audio = listOf(
        DlChoice(HdDownload.Kind.AUDIO, 0, null, a, "صوت بالموسيقى", M4A),
        DlChoice(HdDownload.Kind.AUDIO_PURE, 0, null, pureA,
            if (pureReady) "صوت من غير موسيقى ومن غير سكتات طويلة" else "صوت من غير موسيقى ومن غير سكتات طويلة (الموسيقى هتتشال وقت التحميل)", M4A, approx = true),
    )
    val vids = p.dlVideos.flatMap { o ->
        val total = if (o.bytes > 0 && a > 0) o.bytes + a else -1
        val totalPure = if (o.bytes > 0 && pureA > 0) o.bytes + pureA else -1
        listOf(
            DlChoice(HdDownload.Kind.VIDEO, o.height, o.url, total, "فيديو ${o.height}p", MP4),
            DlChoice(HdDownload.Kind.VIDEO_PURE, o.height, o.url, totalPure, "فيديو ${o.height}p من غير موسيقى", MP4, approx = true),
        )
    }
    return listOf("موسيقى وصوت" to audio, "فيديو" to vids)
}

/** الاختيار الافتراضي: أعلى فيديو، ولو «شيل الموسيقى» شغال يبقى نفس الفيديو من غير موسيقى. */
fun defaultChoice(groups: List<Pair<String, List<DlChoice>>>, pureOn: Boolean): DlChoice {
    val all = groups.flatMap { it.second }
    val v = all.firstOrNull { it.kind == HdDownload.Kind.VIDEO }
    if (!pureOn) return v ?: all.first()
    return (v?.let { x -> all.firstOrNull { it.kind == HdDownload.Kind.VIDEO_PURE && it.height == x.height } })
        ?: all.firstOrNull { it.kind == HdDownload.Kind.AUDIO_PURE } ?: v ?: all.first()
}

/** عدد التحميلات الشغالة، وتحذير من 150 وطالع (من غير أي حد أقصى). */
@Composable
fun DownloadCount() {
    val prog by HdDownload.progress.collectAsState()
    val n = prog.size
    if (n == 0) return
    Text("شغال دلوقتي $n تحميل", fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp).testTag("dlCount"))
    if (n >= HdDownload.WARN_AT)
        Text("تحذير: فيه $n تحميل شغالين مع بعض. مفيش حد أقصى، بس النت والموبايل هيبطّأوا، واللي من غير موسيقى بيتعملوا واحد ورا التاني",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 4.dp).testTag("dlWarn"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSheet(p: Playable, pureReady: Boolean, onDismiss: () -> Unit, onDownload: (DlChoice) -> Unit) {
    val groups = remember(p, pureReady) { choices(p, pureReady) }
    val pureOn = remember { PureEngine.enabled }
    var picked by remember(groups) { mutableStateOf(defaultChoice(groups, pureOn)) }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("dlSheet")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(p.title, fontSize = 15.sp, maxLines = 2)
            DownloadCount()
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                groups.forEach { (title, list) ->
                    Text(title, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    list.forEach { c ->
                        // كل الاختيارات متاحة دايمًا: «من غير موسيقى» بيشيل الموسيقى وقت التحميل لو مش جاهزة
                        Row(Modifier.fillMaxWidth().clickable { picked = c }.padding(vertical = 6.dp).testTag("dl_${c.kind.name}_${c.height}"),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = picked == c, onClick = { picked = c })
                            Text(c.label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                            Text(c.sizeText(), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("dlInfo_${c.kind.name}_${c.height}"))
                        }
                    }
                }
            }
            Button(onClick = { onDownload(picked); onDismiss() }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("dlGo")) {
                Text("تحميل" + picked.sizeText().let { if (it.isEmpty()) "" else " ($it)" })
            }
        }
    }
}
