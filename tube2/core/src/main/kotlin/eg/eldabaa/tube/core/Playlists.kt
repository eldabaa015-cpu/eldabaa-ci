package eg.eldabaa.tube.core

/**
 * قوايم التشغيل اللي المستخدم بيعملها: اسم + فيديوهات مرتبة من غير تكرار.
 * منطق بس (من غير أندرويد) عشان يتختبر؛ الحفظ على التليفون في Store.
 */
class PlaylistBook {
    class Entry(val id: String, var name: String, val videos: OrderedList = OrderedList())

    private val order = OrderedList()
    private val byId = HashMap<String, Entry>()

    val size get() = order.size
    fun ids(): List<String> = order.toList()
    fun get(id: String): Entry? = byId[id]
    fun all(): List<Entry> = order.toList().mapNotNull { byId[it] }

    /** بيرجع id القايمة الجديدة، أو null لو الاسم فاضي. الأحدث بيبقى فوق. */
    fun create(name: String, id: String): String? {
        val n = cleanName(name) ?: return null
        if (id.isBlank() || id in byId) return null
        byId[id] = Entry(id, n)
        order.add(id, atFront = true)
        return id
    }

    /** للتحميل من الحفظ: بيتضاف في الآخر بنفس الترتيب. */
    fun restore(id: String, name: String, videos: List<String>) {
        if (id.isBlank() || id in byId) return
        val e = Entry(id, cleanName(name) ?: "قايمة")
        videos.forEach { e.videos.add(it) }
        byId[id] = e
        order.add(id)
    }

    fun rename(id: String, name: String): Boolean {
        val e = byId[id] ?: return false
        e.name = cleanName(name) ?: return false
        return true
    }

    fun delete(id: String): Boolean {
        if (byId.remove(id) == null) return false
        order.remove(id); return true
    }

    fun add(id: String, video: String): Boolean {
        val e = byId[id] ?: return false
        if (video.isBlank()) return false
        e.videos.add(video); return true
    }

    fun remove(id: String, video: String): Boolean = byId[id]?.videos?.remove(video) ?: false
    fun contains(id: String, video: String): Boolean = byId[id]?.let { video in it.videos } ?: false

    /** كل الفيديوهات في كل القوايم (عشان بياناتها تتحفظ). */
    fun allVideos(): Set<String> = byId.values.flatMapTo(LinkedHashSet()) { it.videos.toList() }

    companion object {
        const val MAX_NAME = 80
        /** الاسم: من غير مسافات زيادة ولا سطور، ولحد 80 حرف. فاضي = مرفوض. */
        fun cleanName(s: String): String? =
            s.replace(Regex("\\s+"), " ").trim().take(MAX_NAME).trim().ifEmpty { null }
    }
}

/** اللي يشتغل بعد ما الفيديو يخلص: أول واحد في طابور «التالي»، وإلا أول مقترح. */
fun <T> pickNext(queue: List<T>, related: List<T>): T? = queue.firstOrNull() ?: related.firstOrNull()

/** فرز فيديوهات القناة: الأحدث = نفس ترتيب يوتيوب، الأكثر مشاهدة = المشاهدات من الكبير للصغير (المجهول آخر). */
fun <T> sortByViews(items: List<T>, views: (T) -> Long): List<T> =
    items.withIndex().sortedWith(compareByDescending<IndexedValue<T>> { views(it.value).coerceAtLeast(-1) }.thenBy { it.index }).map { it.value }
