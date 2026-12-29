package eg.eldabaa.tube.core

import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class LibraryTest {
    @Test fun fuzzAgainstReference() = Fuzz.run("المكتبة والقوايم ضد نموذج مرجعي") { r, _ ->
        val cap = if (r.nextBoolean()) Int.MAX_VALUE else r.nextInt(1, 30)
        val lib = OrderedList(cap); val ref = ArrayList<String>()
        repeat(r.nextInt(1, 60)) {
            val k = "v${r.nextInt(40)}"
            when (r.nextInt(5)) {
                0, 1 -> { val front = r.nextBoolean(); lib.add(k, front); ref.remove(k); if (front) ref.add(0, k) else ref.add(k)
                          while (ref.size > cap) ref.removeAt(if (front) ref.lastIndex else 0) }
                2 -> check(lib.remove(k) == ref.remove(k)) { "حذف مختلف" }
                3 -> if (ref.isNotEmpty()) { val f = r.nextInt(ref.size); val t = r.nextInt(ref.size); lib.move(f, t); ref.add(t, ref.removeAt(f)) }
                else -> if (r.nextInt(10) == 0) { lib.clear(); ref.clear() }
            }
            check(lib.toList() == ref) { "اختلاف: ${lib.toList()} vs $ref" }
            check(lib.toList().toSet().size == lib.size) { "تكرار" }
            check(ref.all { it in lib }) { "index بايظ" }
        }
    }

    @Test fun tenThousandItemsFast() {
        val lib = OrderedList()
        val t0 = System.nanoTime()
        for (i in 0 until 10_000) lib.add("v$i")
        val perAddMs = (System.nanoTime() - t0) / 1e6 / 10_000
        println("RESULT مكتبة 10,000 عنصر: متوسط الإضافة ${"%.3f".format(perAddMs)} ms")
        assertEquals(10_000, lib.size)
        assertTrue(perAddMs < 100.0)
    }
}
