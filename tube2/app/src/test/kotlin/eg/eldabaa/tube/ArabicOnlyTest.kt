package eg.eldabaa.tube

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** قاعدة عمرو: 0 جملة إنجليزي ظاهرة. بيفحص كل نص جوه Text("...") و toast في الكود. */
class ArabicOnlyTest {
    @Test fun noEnglishUiStrings() {
        val src = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()
        assertTrue("ما لقيتش ملفات", src.isNotEmpty())
        val ui = Regex("""(?:Text|makeText|placeholder = \{ Text)\(\s*"([^"]*)"""")
        val bad = ArrayList<String>()
        var checked = 0
        for (f in src) f.readLines().forEachIndexed { i, line ->
            ui.findAll(line).forEach { m ->
                checked++
                val words = Regex("[A-Za-z]{2,}").findAll(m.groupValues[1].replace(Regex("""\$\{[^}]*\}|\$\w+"""), "")).map { it.value }.toList()
                if (words.isNotEmpty()) bad.add("${f.name}:${i + 1} ${m.groupValues[1]}")
            }
        }
        println("RESULT فحص العربي: $checked نص، ${bad.size} فيه إنجليزي")
        assertTrue("نصوص إنجليزي: $bad", bad.isEmpty())
    }
}
