package eg.eldabaa.tube.core

/** قايمة مرتبة من غير تكرار (مشاهدة لاحقًا / قايمة تشغيل / سجل). key = رابط الفيديو المعياري. */
class OrderedList(private val cap: Int = Int.MAX_VALUE) {
    private val items = ArrayList<String>()
    private val index = HashMap<String, Int>()

    val size get() = items.size
    fun toList(): List<String> = items.toList()
    operator fun contains(k: String) = index.containsKey(k)

    /** إضافة في الأول (زي السجل) أو الآخر. لو موجود يتنقل بدل ما يتكرر. */
    fun add(k: String, atFront: Boolean = false) {
        remove(k)
        if (atFront) items.add(0, k) else items.add(k)
        while (items.size > cap) items.removeAt(if (atFront) items.lastIndex else 0)
        reindex()
    }

    fun remove(k: String): Boolean {
        val i = index[k] ?: return false
        items.removeAt(i); reindex(); return true
    }

    fun move(from: Int, to: Int): Boolean {
        if (from !in items.indices || to !in items.indices) return false
        val x = items.removeAt(from); items.add(to, x); reindex(); return true
    }

    fun clear() { items.clear(); index.clear() }

    private fun reindex() { index.clear(); items.forEachIndexed { i, k -> index[k] = i } }
}
