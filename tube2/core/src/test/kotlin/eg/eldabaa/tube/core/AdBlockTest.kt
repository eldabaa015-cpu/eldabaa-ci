package eg.eldabaa.tube.core

import kotlin.random.Random
import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class AdBlockTest {
    private val chars = ('a'..'z') + ('0'..'9') + listOf('-')
    private val tlds = listOf("com", "net", "org", "eg", "io", "co", "tv", "com.eg", "co.uk", "example.com")
    private val safeRoots = listOf("youtube.com", "googlevideo.com", "ytimg.com", "facebook.com", "fbcdn.net")

    private val adsvc = Regex("""(^|.*\.)adservice\.google\.[a-z]{2,6}(\.[a-z]{2,6})?""")

    /** مرجع مستقل بسيط: endsWith على القايمة كلها. */
    private fun oracle(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h in AdBlock.NEVER) return false
        if (AdBlock.HOSTS.any { h == it || h.endsWith(".$it") }) return true
        return adsvc.matches(h)
    }

    private fun label(r: Random, min: Int = 1, max: Int = 12): String {
        val n = r.nextInt(min, max + 1)
        val s = (1..n).map { chars.random(r) }.joinToString("")
        return s.trim('-').ifEmpty { "a" }
    }

    private fun sub(r: Random): String = (1..r.nextInt(1, 4)).joinToString(".") { label(r) }

    @Test fun examples() {
        assertTrue(AdBlock.HOSTS.size >= 40, "القايمة ${AdBlock.HOSTS.size}")
        for (h in listOf("doubleclick.net", "googleads.g.doubleclick.net", "pagead2.googlesyndication.com",
            "ads.youtube.com", "x.ads.youtube.com", "adservice.google.com", "adservice.google.com.eg",
            "an.facebook.com", "ib.adnxs.com", "cdn.taboola.com", "DOUBLECLICK.NET.", "widgets.outbrain.com"))
            assertTrue(AdBlock.isBlocked(h), h)
        for (h in listOf("youtube.com", "www.youtube.com", "m.youtube.com", "rr3---sn-4g5e6nzz.googlevideo.com",
            "i.ytimg.com", "facebook.com", "m.facebook.com", "scontent.xx.fbcdn.net", "video.fcai19-1.fna.fbcdn.net",
            "notdoubleclick.net", "notdoubleclick.net.example.com", "doubleclick.net.example.com",
            "adservice.google.evil.example.com", "myadnxs.com", "facebook.com.taboola", "google.com",
            "accounts.google.com", "", "::1", "192.168.1.1"))
            assertFalse(AdBlock.isBlocked(h), h)
        assertFalse(AdBlock.isBlocked(null))
    }

    @Test fun fuzzBlockedAndSubdomains() = Fuzz.run("حجب: كل اسم في القايمة واللي تحته") { r, _ ->
        val base = AdBlock.HOSTS.random(r)
        val h = when (r.nextInt(3)) { 0 -> base; 1 -> sub(r) + "." + base; else -> (sub(r) + "." + base).uppercase() + if (r.nextBoolean()) "." else "" }
        check(AdBlock.isBlocked(h)) { "المفروض يتحجب: $h" }
        val g = sub(r) + ".adservice.google." + listOf("com", "com.eg", "co.uk", "de", "fr").random(r)
        check(AdBlock.isBlocked(g)) { "المفروض يتحجب: $g" }
    }

    @Test fun fuzzContainsButNotSuffix() = Fuzz.run("مش حجب: الكلمة في النص بس") { r, _ ->
        val base = AdBlock.HOSTS.random(r)
        val h = when (r.nextInt(4)) {
            0 -> label(r) + base                                   // notdoubleclick.net
            1 -> base + "." + tlds.random(r)                       // doubleclick.net.com
            2 -> label(r) + base + "." + sub(r) + "." + tlds.random(r)
            else -> sub(r) + "." + base.replace('.', '-') + "." + tlds.random(r)
        }
        check(!AdBlock.isBlocked(h) || oracle(h)) { "اتحجب غلط: $h" }
        // لازم ما يتحجبش إلا لو المرجع المستقل قال كده (نهاية الاسم فعلًا من القايمة)
        check(AdBlock.isBlocked(h) == oracle(h)) { "مختلف عن المرجع: $h" }
    }

    @Test fun fuzzSafeNeverBlocked() = Fuzz.run("الأساسي عمره ما يتحجب") { r, _ ->
        for (root in safeRoots) check(!AdBlock.isBlocked(root)) { "اتحجب: $root" }
        val root = safeRoots.random(r)
        val h = sub(r) + "." + root
        // تحت الأساسي: يتحجب بس لو نهايته اسم مكتوب بالاسم في القايمة (ads.youtube.com مثلًا)
        check(AdBlock.isBlocked(h) == oracle(h)) { "مختلف عن المرجع: $h" }
        if (!oracle(h)) check(!AdBlock.isBlocked(h)) { "اتحجب غلط: $h" }
    }

    @Test fun fuzzRandomHostsMatchOracle() = Fuzz.run("أي اسم عشوائي = المرجع") { r, _ ->
        val h = when (r.nextInt(3)) {
            0 -> sub(r) + "." + tlds.random(r)
            1 -> sub(r) + "." + (AdBlock.HOSTS + AdBlock.NEVER).random(r)
            else -> label(r) + (AdBlock.HOSTS + AdBlock.NEVER).random(r).drop(r.nextInt(0, 4))
        }
        check(AdBlock.isBlocked(h) == oracle(h)) { "مختلف عن المرجع: $h → ${AdBlock.isBlocked(h)}" }
    }
}
