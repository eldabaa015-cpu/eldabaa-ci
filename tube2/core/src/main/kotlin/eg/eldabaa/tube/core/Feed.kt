package eg.eldabaa.tube.core

/**
 * الهوم: «مقترح ليك» من الفيديوهات اللي بعد آخر حاجات اتفرجت عليها.
 * بنلف على القوايم بالدور (أول واحد من كل قايمة، بعدين التاني...) عشان مايبقاش كله من فيديو واحد،
 * من غير تكرار ومن غير اللي اتفرجت عليه.
 */
object Feed {
    fun merge(lists: List<List<String>>, exclude: Set<String>, cap: Int): List<String> {
        require(cap >= 0)
        val out = LinkedHashSet<String>()
        var i = 0
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        while (i < maxLen && out.size < cap) {
            for (l in lists) {
                if (out.size >= cap) break
                if (i < l.size && l[i] !in exclude) out.add(l[i])
            }
            i++
        }
        return out.toList()
    }
}
