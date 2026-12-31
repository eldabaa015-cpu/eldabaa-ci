package eg.eldabaa.tube.player

import eg.eldabaa.tube.net.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** طابور «التالي»: المستخدم بيضيف له، وأول واحد فيه بيشتغل لما الحالي يخلص. في الذاكرة بس. */
object UpNext {
    private val _items = MutableStateFlow<List<VideoItem>>(emptyList())
    val items: StateFlow<List<VideoItem>> = _items

    /** بيتضاف في الآخر؛ لو موجود مايتكررش. */
    @Synchronized fun add(v: VideoItem) {
        if (_items.value.none { it.url == v.url }) _items.value = _items.value + v
    }
    @Synchronized fun remove(url: String) { _items.value = _items.value.filterNot { it.url == url } }
    @Synchronized fun clear() { _items.value = emptyList() }
    fun contains(url: String) = _items.value.any { it.url == url }
}
