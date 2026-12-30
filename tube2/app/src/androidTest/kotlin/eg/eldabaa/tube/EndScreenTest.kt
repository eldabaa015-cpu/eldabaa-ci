package eg.eldabaa.tube

import android.content.ComponentName
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import eg.eldabaa.tube.data.Store
import eg.eldabaa.tube.net.VideoItem
import eg.eldabaa.tube.player.PlaybackService
import eg.eldabaa.tube.ui.PlayerScreen
import eg.eldabaa.tube.ui.TubeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** آخر الفيديو لازم يظهر قرار (شغّله تاني / وقف) بدل آخر صورة واقفة. */
@RunWith(AndroidJUnit4::class)
class EndScreenTest {
    @get:Rule(order = 0) val notif: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createComposeRule()

    @Test fun endShowsChoices_andReplayRestarts() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val rate = 22050; val n = rate * 2
        val f = File(ctx.cacheDir, "end.wav")
        val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(n * 2)
        repeat(n) { b.putShort(((it % 50) * 300).toShort()) }
        f.writeBytes(b.array())
        val c = MediaController.Builder(ctx, SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java)))
            .buildAsync().get(10, java.util.concurrent.TimeUnit.SECONDS)
        val uri = Uri.fromFile(f).toString()
        rule.setContent {
            TubeTheme { PlayerScreen(c, VideoItem(uri, "تجربة", "", 2, -1, null, false), Store.get(ctx), false, {}, {}, {}) }
        }
        rule.runOnUiThread {
            c.setMediaItem(MediaItem.Builder().setMediaId(uri).setRequestMetadata(
                MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build()).build())
            c.prepare(); c.play()
        }
        rule.waitUntil(15_000) { rule.onAllNodesWithText("شغّله تاني").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("وقف").assertExists()
        rule.onNodeWithText("شغّله تاني").performClick()
        rule.waitUntil(5_000) { var p = false; rule.runOnUiThread { p = c.isPlaying }; p }
        android.util.Log.i("TUBE_RESULT", "end screen: shown + replay ok")
        rule.runOnUiThread { c.stop(); c.release() }
    }
}
