package eg.eldabaa.tube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UpdateFeedTest {
    private fun sha(n: Int) = "%064x".format(n)
    private fun entry(id: String, ver: String, code: Int, s: String) =
        """<div id="entry-$id"><a href="https://drive.google.com/file/d/$id/view">Tube-$ver-vc$code-$s.apk</a></div>"""
    private fun fid(n: Int) = "F" + "%030d".format(n)

    @Test fun basics() {
        val p = entry(fid(1), "2.2.0", 143, sha(1)) + entry(fid(2), "2.3.0", 144, sha(2))
        assertEquals(UpdateFeed.Result.Update(144, "2.3.0", sha(2), fid(2)), UpdateFeed.pick(p, 143) { sha(1) })
        assertEquals(UpdateFeed.Result.UpToDate, UpdateFeed.pick(entry(fid(1), "2.2.0", 143, sha(1)), 143) { sha(1) })
        assertEquals(UpdateFeed.Result.Unverified("same-code-other-sha"), UpdateFeed.pick(entry(fid(1), "2.2.0", 143, sha(9)), 143) { sha(1) })
        assertEquals(UpdateFeed.Result.Unverified("feed-older"), UpdateFeed.pick(entry(fid(1), "2.1.0", 131, sha(1)), 143) { sha(1) })
        assertEquals(UpdateFeed.Result.Unverified("no-tube-file"), UpdateFeed.pick("<html>Cashier-1.0-vc5-${sha(1)}.apk</html>", 143) { null })
        assertEquals(UpdateFeed.Result.Unverified("clash"), UpdateFeed.pick(entry(fid(1), "3.0", 150, sha(1)) + entry(fid(2), "3.0", 150, sha(2)), 143) { null })
    }

    /** 100 ألف فولدر عشوائي: عمره ما يقترح نسخة أقل من أو زي المتثبتة، وعمره ما يقول «أحدث نسخة» ببصمة مختلفة. */
    @Test fun neverOlderFuzz() {
        val n = System.getProperty("fuzz.n")?.toIntOrNull() ?: 5000
        val r = java.util.Random(11); var bad = 0
        repeat(n) {
            val installed = 100 + r.nextInt(100); val mine = sha(r.nextInt(5))
            val files = (0 until r.nextInt(6)).map { Triple(fid(r.nextInt(1000)), 90 + r.nextInt(120), sha(r.nextInt(5))) }
            val page = files.joinToString("") { (id, c, s) -> entry(id, "2.${c % 10}", c, s) } + if (r.nextBoolean()) "junk vc999 Tube-x.apk" else ""
            when (val res = UpdateFeed.pick(page, installed) { mine }) {
                is UpdateFeed.Result.Update -> if (res.code <= installed || files.none { it.second == res.code && it.third == res.sha }) bad++
                UpdateFeed.Result.UpToDate -> if (files.none { it.second == installed && it.third == mine } || files.any { it.second > installed }) bad++
                is UpdateFeed.Result.Unverified -> Unit
            }
        }
        println("RESULT updateFeed: $n random folders, bad=$bad")
        assertEquals(0, bad)
    }
}
