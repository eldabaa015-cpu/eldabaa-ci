package eg.eldabaa.tube.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eg.eldabaa.tube.net.HdDownload

/**
 * «شيل الموسيقى من ملف»: ملف صوت أو فيديو جه من التليفون (مشاركة أو فتح). الشغل بيبدأ على طول ويكمّل في الخلفية،
 * والناتج بنفس النوع في التنزيلات/EldabaaTube. key = مفتاح الشغل من HdDownload.enqueueFile.
 */
@Composable
fun PureFileScreen(key: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val ctx = LocalContext.current
    val prog by HdDownload.progress.collectAsState()
    val names by HdDownload.names.collectAsState()
    val outcomes by HdDownload.outcomes.collectAsState()
    var title by remember(key) { mutableStateOf("") }
    val liveName = names[key]
    LaunchedEffect(liveName) { if (liveName != null) title = liveName }
    val pc = prog[key]
    val oc = outcomes[key]
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp).testTag("pureFile")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("رجوع") }
                Text("شيل الموسيقى من ملف", fontSize = 18.sp)
            }
            if (title.isNotEmpty()) Text(title, fontSize = 15.sp, maxLines = 2, modifier = Modifier.padding(vertical = 8.dp))
            when {
                pc != null -> {
                    Text("الموسيقى بتتشال: $pc%", modifier = Modifier.testTag("pureFilePercent"))
                    LinearProgressIndicator(progress = { pc / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    Text("تقدر تقفل الصفحة أو تخرج من التطبيق، الشغل هيكمّل وهتلاقيه في «أنا» ← التحميلات.", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                oc?.uri != null -> {
                    Text("خلصت: الملف من غير موسيقى اتحفظ في التنزيلات.", modifier = Modifier.testTag("pureFileDone"))
                    Button(onClick = {
                        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(oc.uri, oc.mime)
                            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { ctx.startActivity(i) }.onFailure {
                            android.widget.Toast.makeText(ctx, "مفيش برنامج على الموبايل يفتح الملف ده", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }, modifier = Modifier.padding(vertical = 8.dp)) { Text("افتح الملف") }
                }
                oc?.error != null -> Text(oc.error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("pureFileError"))
                else -> Text("بيجهّز الملف")
            }
        }
    }
}
