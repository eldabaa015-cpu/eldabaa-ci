package eg.eldabaa.tube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import androidx.test.rule.GrantPermissionRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiTest {
    @get:Rule(order = 0) val notif: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    /** تعليمة عمرو (4): 3 أيقونات تحت بالظبط زي يوتيوب. و(3): الإعدادات أساسي والمواقع مطوية. */
    @Test fun threeTabsLikeYoutube() {
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()
        rule.onNodeWithText("شورتس").assertIsDisplayed()
        rule.onNodeWithText("أنا").assertIsDisplayed()
        rule.onAllNodes(hasText("مكتبتي") or hasText("المواقع") or hasText("الاشتراكات")).assertCountEquals(0)
        rule.onNodeWithTag("search").assertExists()
        rule.onNodeWithText("أنا").performClick()
        rule.onNodeWithTag("profile").assertExists()
        rule.onNodeWithText("التحميلات").performClick()
        rule.onNodeWithTag("downloads").assertExists()
        rule.onNodeWithText("رجوع").performClick()
        rule.onNodeWithText("الإعدادات").performClick()
        rule.onNodeWithTag("pureSwitch").assertExists()
        rule.onNodeWithText("النسخة", substring = true).assertExists()
        rule.onAllNodesWithContentDescription("يوتيوب ميوزك").assertCountEquals(0)   // الإعدادات أساسي بس، مفيش مواقع
        rule.onNodeWithText("رجوع").performClick()
        rule.onNodeWithText("المواقع").performClick()
        val names = listOf("يوتيوب", "يوتيوب ميوزك", "فيسبوك", "إنستجرام", "تيك توك", "إكس", "سناب شات", "تليجرام",
            "ساوند كلاود", "فيميو", "ديلي موشن", "تويتش", "بنترست", "ريديت", "ثريدز", "سبوتيفاي")
        var found = 0
        for (n in names) { rule.onNodeWithContentDescription(n).performScrollTo().assertExists(); found++ }
        android.util.Log.i("TUBE_RESULT", "tabs=3 settings basic, profile rows ok, site tiles: $found/16")
    }

    @Test fun rotate50TimesNoCrash() {
        repeat(50) { i ->
            rule.activity.runOnUiThread {
                rule.activity.requestedOrientation = if (i % 2 == 0) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            rule.waitForIdle()
        }
        rule.onNodeWithText("الرئيسية").assertExists()
    }
}
