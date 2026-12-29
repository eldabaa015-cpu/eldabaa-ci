package eg.eldabaa.tube.data

import android.content.Context
import eg.eldabaa.tube.core.OrderedList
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

    private val _later = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _history = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _searches = MutableStateFlow<List<String>>(emptyList())
    val watchLater: StateFlow<List<VideoItem>> = _later
    val watchHistory: StateFlow<List<VideoItem>> = _history
    val searchHistory: StateFlow<List<String>> = _searches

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
    }

    private fun save() {
        val m = JSONObject()
        (later.toList() + history.toList()).distinct().forEach { u -> meta[u]?.let { m.put(u, it.toJson()) } }
        prefs.edit()
            .putString("meta", m.toString())
            .putString("later", JSONArray(later.toList()).toString())
            .putString("history", JSONArray(history.toList()).toString())
            .putString("searches", JSONArray(searches.toList()).toString())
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
