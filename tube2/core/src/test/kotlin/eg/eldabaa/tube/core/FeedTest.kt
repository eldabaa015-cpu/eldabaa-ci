package eg.eldabaa.tube.core

import eg.eldabaa.tube.core.Fuzz.check
import kotlin.test.Test

class FeedTest {
    @Test fun fuzzFeed() = Fuzz.run("الهوم: مقترحات من غير تكرار ولا اللي اتشاف ومتوزعة") { r, _ ->
        val pool = r.nextInt(1, 60)
        val lists = List(r.nextInt(0, 6)) { List(r.nextInt(0, 30)) { "v${r.nextInt(pool)}" } }
        val exclude = (0 until r.nextInt(0, 10)).map { "v${r.nextInt(pool)}" }.toSet()
        val cap = r.nextInt(0, 40)
        val f = Feed.merge(lists, exclude, cap)
        check(f.size <= cap) { "أكتر من الحد" }
        check(f.toSet().size == f.size) { "فيه تكرار" }
        check(f.none { it in exclude }) { "فيه فيديو اتشاف" }
        val all = lists.flatten().filter { it !in exclude }.toSet()
        check(f.all { it in all }) { "فيديو مش من القوايم" }
        check(f.size == minOf(cap, all.size)) { "ناقص: ${f.size} بدل ${minOf(cap, all.size)}" }
        // التوزيع: أول عنصر صالح من كل قايمة لازم يظهر قبل تاني عنصر من أي قايمة
        val firsts = lists.mapNotNull { l -> l.firstOrNull { it !in exclude } }.distinct()
        if (cap >= firsts.size && lists.all { l -> l.isEmpty() || l[0] !in exclude }) check(f.take(firsts.size).toSet() == firsts.toSet()) { "مش متوزعة بالدور" }
    }
}
