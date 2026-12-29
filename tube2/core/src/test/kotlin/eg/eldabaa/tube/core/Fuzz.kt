package eg.eldabaa.tube.core

import kotlin.random.Random

object Fuzz {
    val n: Int = System.getProperty("fuzz.n")?.toIntOrNull() ?: 100_000
    fun run(name: String, seed: Long = 20261228, body: (Random, Int) -> Unit) {
        val rnd = Random(seed)
        val t0 = System.nanoTime()
        for (i in 0 until n) {
            try { body(rnd, i) } catch (e: Throwable) { throw AssertionError("[$name] فشل في الحالة $i (seed=$seed): ${e.message}", e) }
        }
        println("RESULT $name: $n/$n نجح في ${(System.nanoTime() - t0) / 1_000_000} ms")
    }
    fun check(c: Boolean, msg: () -> String) { if (!c) throw AssertionError(msg()) }
}
