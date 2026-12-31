package eg.eldabaa.tube.data

import android.content.Context
import eg.eldabaa.tube.core.OrderedList
import eg.eldabaa.tube.core.PlaylistBook
import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** المكتبة: مشاهدة لاحقًا، السجل، سجل البحث. محفوظة على التليفون بس. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val meta = HashMap<String, VideoItem>()

    private val later = OrderedList()
    private val history = OrderedList(cap = 500)
    private val searches = OrderedList(cap = 100)
    private val subs = OrderedList(cap = 500)
    private val subMeta = HashMap<String, Pair<String, String?>>() // رابط القناة -> (الاسم، الصورة)
    private val _subs = MutableStateFlow<List<Channel>>(emptyList())
    /** القنوات اللي اشتركت فيها (محفوظة على التليفون). */
    val subscriptions: StateFlow<List<Channel>> = _subs
    data class Channel(val url: String, val name: String, val avatar: String?)
    /** الحساب المربوط (من دخول جوجل): الاسم والصورة، محفوظين عشان يبانوا على طول. */
    data class Account(val name: String, val photo: String?, val handle: String?)
    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account
    fun setAccount(a: Account?) {
        _account.value = a
        prefs.edit().apply { if (a == null) remove("account") else putString("account", JSONObject().put("n", a.name).put("p", a.photo ?: "").put("h", a.handle ?: "").toString()) }.apply()
    }
    /** اشتراكات الحساب المربوط: بتتضاف للمحلية (اللي اشتركت فيه من التطبيق بيفضل). */
    fun importSubs(list: List<Channel>) {
        for (c in list.asReversed()) { subMeta[c.url] = c.name to c.avatar; if (c.url !in subs) subs.add(c.url, atFront = true) }
        save()
    }
    fun isSubscribed(url: String) = url in subs
    fun toggleSubscribe(url: String, name: String, avatar: String?) {
        subMeta[url] = name to avatar
        if (!subs.remove(url)) subs.add(url, atFront = true)
        save()
    }

    private val _later = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _history = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _searches = MutableStateFlow<List<String>>(emptyList())
    val watchLater: StateFlow<List<VideoItem>> = _later
    val watchHistory: StateFlow<List<VideoItem>> = _history
    val searchHistory: StateFlow<List<String>> = _searches

    /** قوايم التشغيل اللي المستخدم عملها (اسم + فيديوهات بالترتيب). */
    data class Playlist(val id: String, val name: String, val videos: List<VideoItem>)
    private val book = PlaylistBook()
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    /** بيرجع id القايمة، أو null لو الاسم فاضي. */
    fun createPlaylist(name: String): String? {
        var id: String
        do { id = "pl" + System.currentTimeMillis().toString(36) + (0..9999).random() } while (book.get(id) != null)
        return book.create(name, id)?.also { save() }
    }
    fun renamePlaylist(id: String, name: String): Boolean = book.rename(id, name).also { if (it) save() }
    fun deletePlaylist(id: String) { if (book.delete(id)) save() }
    fun addToPlaylist(id: String, v: VideoItem) { meta[v.url] = v; if (book.add(id, v.url)) save() }
    fun removeFromPlaylist(id: String, url: String) { if (book.remove(id, url)) save() }
    fun isInPlaylist(id: String, url: String) = book.contains(id, url)

    init { load() }

    fun isLater(url: String) = url in later
    fun toggleLater(v: VideoItem) { meta[v.url] = v; if (!later.remove(v.url)) later.add(v.url, atFront = true); save() }
    fun watched(v: VideoItem) { meta[v.url] = v; history.add(v.url, atFront = true); save() }
    fun searched(q: String) { val t = q.trim(); if (t.isNotEmpty()) { searches.add(t, atFront = true); save() } }
    fun clearSearches() { searches.clear(); save() }
    fun clearHistory() { history.clear(); save() }

    private fun publish() {
        _later.value = later.toList().mapNotNull { meta[it] }
        _history.value = history.toList().mapNotNull { meta[it] }
        _searches.value = searches.toList()
        _playlists.value = book.all().map { e -> Playlist(e.id, e.name, e.videos.toList().mapNotNull { meta[it] }) }
        _subs.value = subs.toList().map { u -> subMeta[u].let { Channel(u, it?.first ?: "", it?.second) } }
    }

    private fun save() {
        val m = JSONObject()
        (later.toList() + history.toList() + book.allVideos()).distinct().forEach { u -> meta[u]?.let { m.put(u, it.toJson()) } }
        prefs.edit()
            .putString("meta", m.toString())
            .putString("later", JSONArray(later.toList()).toString())
            .putString("history", JSONArray(history.toList()).toString())
            .putString("searches", JSONArray(searches.toList()).toString())
            .putString("playlists", JSONArray(book.all().map { e -> JSONObject().put("id", e.id).put("n", e.name).put("v", JSONArray(e.videos.toList())) }).toString())
            .putString("subs", JSONArray(subs.toList().map { u -> JSONObject().put("u", u).put("n", subMeta[u]?.first ?: "").put("a", subMeta[u]?.second ?: "") }).toString())
            .apply()
        publish()
    }

    private fun load() {
        runCatching {
            val m = JSONObject(prefs.getString("meta", "{}")!!)
            m.keys().forEach { k -> meta[k] = m.getJSONObject(k).toItem() }
            fun arr(key: String) = JSONArray(prefs.getString(key, "[]")).let { a -> List(a.length()) { a.getString(it) } }
            arr("later").forEach { later.add(it) }
            arr("history").forEach { history.add(it) }
            arr("searches").forEach { searches.add(it) }
            JSONArray(prefs.getString("subs", "[]")).let { a -> for (i in 0 until a.length()) { val o = a.getJSONObject(i); val u = o.getString("u"); subMeta[u] = o.optString("n") to o.optString("a").ifEmpty { null }; subs.add(u) } }
            JSONArray(prefs.getString("playlists", "[]")).let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i); val v = o.optJSONArray("v") ?: JSONArray()
                    book.restore(o.getString("id"), o.optString("n"), List(v.length()) { v.getString(it) })
                }
            }
            prefs.getString("account", null)?.let { val o = JSONObject(it); _account.value = Account(o.getString("n"), o.optString("p").ifEmpty { null }, o.optString("h").ifEmpty { null }) }
        }.onFailure { android.util.Log.e("Store", "المكتبة ما اتقرتش", it) }
        publish()
    }

    private fun VideoItem.toJson() = JSONObject().put("u", url).put("t", title).put("c", channel)
        .put("d", durationSec).put("v", views).put("i", thumb ?: "").put("s", isShort)
    private fun JSONObject.toItem() = VideoItem(getString("u"), getString("t"), getString("c"),
        getLong("d"), getLong("v"), optString("i").ifEmpty { null }, optBoolean("s"))

    companion object {
        @Volatile private var inst: Store? = null
        fun get(c: Context): Store = inst ?: synchronized(this) { inst ?: Store(c.applicationContext).also { inst = it } }
    }
}
