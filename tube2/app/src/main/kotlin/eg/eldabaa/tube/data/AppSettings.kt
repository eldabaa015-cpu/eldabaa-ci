package eg.eldabaa.tube.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** إعدادات محفوظة: أعلى جودة تشغيل. */
object AppSettings {
    private const val KEY = "max_height"
    val choices = listOf(480, 720, 1080)
    private val _maxHeight = MutableStateFlow(720)
    val maxHeight: StateFlow<Int> = _maxHeight
    private var ctx: Context? = null
    fun init(c: Context) { ctx = c.applicationContext; _maxHeight.value = prefs()?.getInt(KEY, 720) ?: 720 }
    fun setMaxHeight(h: Int) { _maxHeight.value = h; prefs()?.edit()?.putInt(KEY, h)?.apply() }
    private fun prefs() = ctx?.getSharedPreferences("settings", Context.MODE_PRIVATE)
}
