package eg.eldabaa.tube.core

import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class PlaylistsTest {
    @Test fun basics() {
        val b = PlaylistBook()
        assertNull(b.create("   ", "a"))
        assertEquals("a", b.create("  أناشيد \n الصبح ", "a"))
        assertEquals("أناشيد الصبح", b.get("a")!!.name)
        assertNull(b.create("تاني", "a"), "id مكرر")
        b.create("قصايد", "b")
        assertEquals(listOf("b", "a"), b.ids())
        assertTrue(b.add("a", "v1")); assertTrue(b.add("a", "v2")); assertTrue(b.add("a", "v1"))
        assertEquals(listOf("v2", "v1"), b.get("a")!!.videos.toList())
        assertFalse(b.add("x", "v1"))
        assertFalse(b.rename("a", "  "))
        assertTrue(b.rename("a", "جديد")); assertEquals("جديد", b.get("a")!!.name)
        assertEquals(PlaylistBook.MAX_NAME, PlaylistBook.cleanName("ا".repeat(500))!!.length)
        assertTrue(b.delete("a")); assertFalse(b.delete("a"))
        assertEquals(listOf("b"), b.ids()); assertFalse(b.contains("a", "v2"))
    }

    @Test fun fuzzAgainstReference() = Fuzz.run("قوايم التشغيل ضد نموذج مرجعي") { r, _ ->
        val b = PlaylistBook()
        val ref = LinkedHashMap<String, Pair<String, ArrayList<String>>>() // ترتيب العرض: الأحدث أول
        val order = ArrayList<String>()
        var next = 0
        repeat(r.nextInt(1, 40)) {
            val id = "p${r.nextInt(8)}"; val v = "v${r.nextInt(12)}"
            when (r.nextInt(6)) {
                0 -> { val nid = "p${next++ % 8}"; val name = if (r.nextInt(5) == 0) " " else "قايمة ${r.nextInt(100)}"
                       val got = b.create(name, nid)
                       if (name.isBlank() || nid in ref) check(got == null) { "اتعملت قايمة غلط" }
                       else { check(got == nid) { "ما اتعملتش" }; ref[nid] = name to ArrayList(); order.add(0, nid) } }
                1 -> { val ok = b.add(id, v); check(ok == (id in ref)) { "إضافة" }; ref[id]?.second?.let { it.remove(v); it.add(v) } }
                2 -> { val ok = b.remove(id, v); check(ok == (ref[id]?.second?.remove(v) ?: false)) { "شيل" } }
                3 -> { val ok = b.delete(id); check(ok == (ref.remove(id) != null)) { "مسح" }; order.remove(id) }
                4 -> { val ok = b.rename(id, "اسم $v"); check(ok == (id in ref)) { "تغيير اسم" }; ref[id]?.let { ref[id] = "اسم $v" to it.second } }
                else -> check(b.contains(id, v) == (ref[id]?.second?.contains(v) ?: false)) { "موجود؟" }
            }
            check(b.ids() == order) { "ترتيب القوايم: ${b.ids()} vs $order" }
            for ((k, p) in ref) {
                val e = b.get(k)!!
                check(e.name == p.first && e.videos.toList() == p.second) { "محتوى $k" }
            }
        }
    }

    @Test fun nextAndSort() {
        assertEquals("q1", pickNext(listOf("q1", "q2"), listOf("r1")))
        assertEquals("r1", pickNext(emptyList(), listOf("r1")))
        assertNull(pickNext(emptyList<String>(), emptyList()))
        val items = listOf("a" to 5L, "b" to -1L, "c" to 100L, "d" to 5L)
        assertEquals(listOf("c", "a", "d", "b"), sortByViews(items) { it.second }.map { it.first })
    }
}
