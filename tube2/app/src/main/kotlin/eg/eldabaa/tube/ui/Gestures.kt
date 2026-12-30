package eg.eldabaa.tube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.MediaController
import kotlinx.coroutines.delay

/**
 * إيماءات على الفيديو زي يوتيوب:
 * دوستين يمين = +10، دوستين شمال = -10 (الخط الزمني من الشمال لليمين دايمًا)،
 * دوسة طويلة = سرعة 2x لحد ما تشيل صباعك، قرص = زوم وتحريك، دوسة واحدة = تظهر/تخفي التحكم.
 */
@Composable
fun VideoGestures(
    controller: MediaController?,
    onSingleTap: () -> Unit,
    scale: Float,
    onTransform: (zoom: Float, panX: Float, panY: Float) -> Unit,
) {
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hint) { if (hint != null && hint != "2x") { delay(700); hint = null } }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(controller) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { o ->
                        val c = controller ?: return@detectTapGestures
                        if (o.x < size.width / 2f) { c.seekBack(); hint = "-10" } else { c.seekForward(); hint = "+10" }
                    },
                    onPress = {
                        val c = controller
                        val released = withTimeoutOrNullPress { tryAwaitRelease() }
                        if (!released && c != null) {
                            val old = c.playbackParameters
                            c.playbackParameters = PlaybackParameters(2f)
                            hint = "2x"
                            tryAwaitRelease()
                            c.playbackParameters = old
                            hint = null
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ -> onTransform(zoom, pan.x, pan.y) }
            }
    ) {
        hint?.let {
            Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center)
                .background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp))
        }
        if (scale > 1.01f) {
            Text("زوم ${(scale * 100).toInt()}%", color = Color.White, modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                .background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
}

/** بيرجع true لو الصباع اترفع قبل 450 مللي (يعني مش دوسة طويلة). */
private suspend fun androidx.compose.foundation.gestures.PressGestureScope.withTimeoutOrNullPress(
    block: suspend () -> Boolean,
): Boolean = kotlinx.coroutines.withTimeoutOrNull(450) { block() } ?: false

/** آخر الفيديو: قرار ظاهر بدل آخر صورة واقفة. */
@Composable
fun EndChoices(hasNext: Boolean, onNext: () -> Unit, onReplay: () -> Unit, onStop: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xB3000000))) {
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hasNext) androidx.compose.material3.Button(onClick = onNext) { Text("التالي") }
            androidx.compose.material3.OutlinedButton(onClick = onReplay) { Text("شغّله تاني", color = Color.White) }
            androidx.compose.material3.TextButton(onClick = onStop) { Text("وقف", color = Color.White) }
        }
    }
}
