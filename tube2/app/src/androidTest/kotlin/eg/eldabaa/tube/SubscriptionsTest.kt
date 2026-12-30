package eg.eldabaa.tube

import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eg.eldabaa.tube.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** الاشتراكات محفوظة على التليفون: اشترك/الغي 200 قناة وافتح التطبيق من جديد، نفس القايمة بنفس الترتيب. */
@RunWith(AndroidJUnit4::class)
class SubscriptionsTest {
    @Test fun subscribeUnsubscribeSurvivesRestart_200channels() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("library", 0).edit().clear().commit()
        val s = Store(ctx)
        val model = ArrayList<String>()
        val r = kotlin.random.Random(31)
        repeat(1000) {
            val u = "https://www.youtube.com/channel/UC${r.nextInt(200)}"
            s.toggleSubscribe(u, "قناة ${u.takeLast(3)}", null)
            if (!model.remove(u)) model.add(0, u)
        }
        assertEquals(model, s.subscriptions.value.map { it.url })
        val again = Store(ctx)
        assertEquals("بعد إعادة الفتح", model, again.subscriptions.value.map { it.url })
        assertTrue(again.subscriptions.value.all { it.name.startsWith("قناة") })
        Log.i("TUBE_RESULT", "subscriptions: 1000 toggles on 200 channels, ${model.size} kept, same after restart")
        ctx.getSharedPreferences("library", 0).edit().clear().commit()
    }
}
