package eg.eldabaa.tube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountGateTest {
    private val g = listOf(AccountGate.SCOPE)
    @Test fun sameAccount() = assertTrue(AccountGate.identityMatches("amr@gmail.com", " Amr@Gmail.com ", g))
    @Test fun otherAccount() = assertFalse(AccountGate.identityMatches("amr@gmail.com", "other@gmail.com", g))
    @Test fun missing() {
        assertFalse(AccountGate.identityMatches("amr@gmail.com", null, g))
        assertFalse(AccountGate.identityMatches("", "", g))
        assertFalse(AccountGate.identityMatches(null, "amr@gmail.com", g))
        assertFalse(AccountGate.identityMatches("amr@gmail.com", "amr@gmail.com", emptyList()))
    }
    /** 100 ألف سلسلة صفحات عشوائية: الحارس بيوقف عند أول تكرار أو فراغ أو بعد 500، وعمره ما يعدّي حلقة. */
    @Test fun randomPagination() {
        val n = System.getProperty("fuzz.n")?.toIntOrNull() ?: 2000
        val r = java.util.Random(7); var bad = 0
        repeat(n) {
            val seen = HashSet<String>(); val toks = ArrayList<String?>()
            var page = 1; var tok: String? = null; var stoppedAt = -1
            while (page <= 600) {
                if (!AccountGate.nextPage(tok, page, seen)) { stoppedAt = page; break }
                toks += tok
                tok = when (r.nextInt(40)) { 0 -> null; 1 -> " "; 2 -> toks.filterNotNull().randomOrNull(); else -> "t${r.nextInt(100000)}" }
                if (tok == null && page > 1) { stoppedAt = 0; break }
                page++
            }
            val dup = toks.filterNotNull().let { it.size != it.toSet().size }
            if (dup || page > 501 && stoppedAt != 501) bad++
        }
        println("RESULT accountGate pagination: $n chains, bad=$bad")
        assertEquals(0, bad)
    }
}
