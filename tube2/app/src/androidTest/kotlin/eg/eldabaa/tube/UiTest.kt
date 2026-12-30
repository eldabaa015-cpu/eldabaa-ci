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

    @Test fun arabicTabsAndSearchExist() {
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()
        rule.onNodeWithText("مكتبتي").assertIsDisplayed().performClick()
        rule.onNodeWithText("شاهد لاحقًا (0)", substring = true).assertExists()
        rule.onNodeWithText("الإعدادات").performClick()
        rule.onNodeWithText("رقم النسخة", substring = true).assertExists()
        rule.onNodeWithText("الرئيسية").performClick()
        rule.onNodeWithTag("search").assertExists()
        rule.onNodeWithText("اقتراحات").assertExists()
    }

    @Test fun sixteenSiteTilesWithLogos() {
        rule.onNodeWithText("المواقع").performClick()
        val names = listOf("يوتيوب", "يوتيوب ميوزك", "فيسبوك", "إنستجرام", "تيك توك", "إكس", "سناب شات", "تليجرام",
            "ساوند كلاود", "فيميو", "ديلي موشن", "تويتش", "بنترست", "ريديت", "ثريدز", "سبوتيفاي")
        var found = 0
        for (n in names) { rule.onNodeWithContentDescription(n).performScrollTo().assertExists(); found++ }
        android.util.Log.i("TUBE_RESULT", "site tiles: $found/16 with logo")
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
