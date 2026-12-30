package eg.eldabaa.tube.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** اختيار عمرو 14 ديسمبر: خلفية بيضا + تركواز/نعناعي، والمشغّل غامق. */
object TubeColors {
    val Turquoise = Color(0xFF0FB5AE)
    val TurquoiseDark = Color(0xFF087F7A)
    val Mint = Color(0xFFDDF6F3)
    val Ink = Color(0xFF111A19)
    val Muted = Color(0xFF5A6B69)
    val PlayerBg = Color(0xFF0B0F0F)
}

@Composable
fun TubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = TubeColors.Turquoise,
            onPrimary = Color.White,
            primaryContainer = TubeColors.Mint,
            onPrimaryContainer = TubeColors.TurquoiseDark,
            secondary = TubeColors.TurquoiseDark,
            background = Color.White,
            surface = Color.White,
            onBackground = TubeColors.Ink,
            onSurface = TubeColors.Ink,
            onSurfaceVariant = TubeColors.Muted,
        ),
        content = content,
    )
}

/** الوقت والمشاهدات بأرقام إنجليزي دايمًا (قاعدة عمرو). */
object Fmt {
    fun duration(sec: Long): String {
        if (sec <= 0) return ""
        val h = sec / 3600; val m = sec / 60 % 60; val s = sec % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(java.util.Locale.US, "%d:%02d", m, s)
    }
    /** أرقام بالعربي: 1.2 مليون، 35 ألف (من غير M و K). */
    fun count(v: Long): String = when {
        v < 0 -> ""
        v >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.1f مليار", v / 1e9).replace(".0 ", " ")
        v >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f مليون", v / 1e6).replace(".0 ", " ")
        v >= 1_000 -> String.format(java.util.Locale.US, "%.0f ألف", v / 1e3)
        else -> v.toString()
    }
    fun views(v: Long): String = if (v < 0) "" else "${count(v)} مشاهدة"
}
