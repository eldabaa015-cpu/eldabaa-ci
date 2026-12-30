package eg.eldabaa.tube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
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
    onSwipe: ((up: Boolean) -> Unit)? = null,
) {
    var hint by remember { mutableStateOf<String?>(null) }
    val swipeNow by rememberUpdatedState(onSwipe)
    val scaleNow by rememberUpdatedState(scale)
    val transformNow by rememberUpdatedState(onTransform)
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
            .pointerInput(onSwipe != null) {
                // قرص وتحريك للزوم، ولو مفيش زوم والسحب رأسي طويل = سحبة شورتس
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var totalZoom = 1f; var dx = 0f; var dy = 0f; var pointers = 1
                    do {
                        val e = awaitPointerEvent()
                        pointers = maxOf(pointers, e.changes.size)
                        val z = e.calculateZoom(); val p = e.calculatePan()
                        totalZoom *= z; dx += p.x; dy += p.y
                        if (pointers > 1 || scaleNow > 1.01f) { transformNow(z, p.x, p.y); e.changes.forEach { if (it.positionChanged()) it.consume() } }
                    } while (e.changes.any { it.pressed })
                    val swipe = swipeNow
                    if (swipe != null && pointers == 1 && scaleNow <= 1.01f && kotlin.math.abs(dy) > 150.dp.toPx() && kotlin.math.abs(dy) > 2 * kotlin.math.abs(dx)) swipe(dy < 0)
                }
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
