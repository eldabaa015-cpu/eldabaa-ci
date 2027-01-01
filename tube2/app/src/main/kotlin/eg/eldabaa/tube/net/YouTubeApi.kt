package eg.eldabaa.tube.net

import eg.eldabaa.tube.core.AccountGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** بيانات الحساب من YouTube Data API v3 الرسمي: الاسم والصورة أول حاجة، وبعدين الاشتراكات صفحة صفحة. */
object YouTubeApi {
    data class Sub(val title: String, val avatar: String, val channelId: String)
    /** handle = الـ@ بتاع القناة (snippet.customUrl)، null لو القناة مالهاش. */
    data class Me(val name: String, val avatar: String, val channelId: String, val subs: List<Sub>, val complete: Boolean, val handle: String? = null)

    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS).build()

    suspend fun load(token: String, onPage: suspend (Me) -> Unit): Me = withContext(Dispatchers.IO) {
        fun get(url: String): JSONObject = client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build())
            .execute().use { r -> val b = r.body?.string().orEmpty(); if (!r.isSuccessful) error("E_HTTP_${r.code}"); JSONObject(b) }
        val item = get("https://youtube.googleapis.com/youtube/v3/channels?part=snippet&mine=true").optJSONArray("items")?.optJSONObject(0) ?: error("E_NO_CHANNEL")
        val sn = item.optJSONObject("snippet") ?: error("E_NO_CHANNEL")
        val th = sn.optJSONObject("thumbnails")
        val name = sn.optString("title"); val channelId = item.optString("id")
        val avatar = (th?.optJSONObject("high") ?: th?.optJSONObject("medium") ?: th?.optJSONObject("default"))?.optString("url").orEmpty()
        if (name.isBlank() || channelId.isBlank()) error("E_NO_CHANNEL")
        val handle = handleOf(sn.optString("customUrl"))
        onPage(Me(name, avatar, channelId, emptyList(), false, handle))
        val subs = ArrayList<Sub>(); val seenTok = HashSet<String>(); val seenCh = HashSet<String>()
        var tok: String? = null; var pages = 0
        do {
            coroutineContext.ensureActive()
            if (!AccountGate.nextPage(tok, ++pages, seenTok)) error("E_INCOMPLETE_SUBS")
            val u = "https://youtube.googleapis.com/youtube/v3/subscriptions".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet").addQueryParameter("mine", "true")
                .addQueryParameter("maxResults", "50").addQueryParameter("order", "alphabetical")
                .apply { tok?.let { addQueryParameter("pageToken", it) } }.build().toString()
            val page = get(u)
            val items = page.optJSONArray("items") ?: error("E_INCOMPLETE_SUBS")
            for (i in 0 until items.length()) {
                val s = items.optJSONObject(i)?.optJSONObject("snippet") ?: continue
                val id = s.optJSONObject("resourceId")?.optString("channelId").orEmpty()
                if (id.isBlank() || !seenCh.add(id)) continue
                subs += Sub(s.optString("title"), s.optJSONObject("thumbnails")?.optJSONObject("default")?.optString("url").orEmpty(), id)
            }
            tok = page.optString("nextPageToken").ifBlank { null }
            onPage(Me(name, avatar, channelId, subs.toList(), tok == null, handle))
        } while (tok != null)
        Me(name, avatar, channelId, subs.toList(), true, handle)
    }

    /** customUrl بييجي «@name» (أو قديم من غير @): بيرجع دايمًا بـ@، وnull لو فاضي. */
    fun handleOf(customUrl: String?): String? {
        val c = customUrl?.trim().orEmpty()
        if (c.isEmpty() || c == "null") return null
        return if (c.startsWith("@")) c else "@$c"
    }
}
