package eg.eldabaa.tube.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.MediaFormat

data class VideoItem(
    val url: String,
    val title: String,
    val channel: String,
    val durationSec: Long,
    val views: Long,
    val thumb: String?,
    val isShort: Boolean,
)

data class Playable(
    val pageUrl: String,
    val title: String,
    val channel: String,
    val durationSec: Long,
    val thumb: String?,
    val videoUrl: String?,     // فيديو من غير صوت (أو فيديو بصوت لو audioUrl = null)
    val audioUrl: String?,
    val hlsUrl: String?,
    val muxedUrl: String?,     // ملف واحد فيه الصورة والصوت (للتحميل)
    val related: List<VideoItem>,
    val channelUrl: String? = null,
    /** للتحميل بجودة عالية: صورة لوحدها (H.264 لحد 1080) + صوت m4a، وبيتدمجوا على التليفون. */
    val dlVideoUrl: String? = null,
    val dlAudioUrl: String? = null,
    val dlHeight: Int = 0,
    /** اختيارات التحميل زي سناب تيوب: كل جودة بحجمها قبل الدوس. */
    val dlVideos: List<DlOpt> = emptyList(),
    val dlAudioBytes: Long = -1,
)

data class DlOpt(val height: Int, val url: String, val bytes: Long)

data class ChannelPage(val url: String, val name: String, val avatar: String?, val subscribers: Long, val videos: List<VideoItem>, val shorts: List<VideoItem>)

/** السحب جوه التليفون نفسه (قاعدة: السيرفر ما يسحبش من يوتيوب). */
object Extractor {
    private val yt get() = ServiceList.YouTube

    /** شورتس: من بحث حقيقي، الفيديوهات القصيرة بس (3 دقايق أو أقل زي يوتيوب دلوقتي، أو معلّمة شورت). */
    suspend fun shorts(queries: List<String>): List<VideoItem> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, VideoItem>()
        for (q in queries) {
            runCatching { kotlinx.coroutines.withTimeout(20_000) { search("$q #shorts") } }
                .onSuccess { l -> l.filter { it.isShort || it.durationSec in 1..180 }.forEach { out.putIfAbsent(it.url, it.copy(isShort = true)) } }
                .onFailure { android.util.Log.w("Extractor", "shorts $q", it) }
            if (out.size >= 60) break
        }
        out.values.toList()
    }

    suspend fun search(query: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val ex = yt.getSearchExtractor(query)
        ex.fetchPage()
        ex.initialPage.items.filterIsInstance<StreamInfoItem>().map { it.toItem() }
    }

    /** نفس الفيديو بيتطلب مرتين (المشغّل + الشاشة): بنحفظ آخر 20 لمدة 5 دقايق عشان مانستناش النت مرتين. */
    private val recent = object : LinkedHashMap<String, Pair<Long, Playable>>(32, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<Long, Playable>>) = size > 20
    }
    private val inflight = HashMap<String, kotlinx.coroutines.Deferred<Playable>>()
    private val cacheScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    suspend fun load(pageUrl: String, maxHeight: Int = eg.eldabaa.tube.data.AppSettings.maxHeight.value): Playable {
        val now = System.currentTimeMillis()
        val d = synchronized(recent) {
            recent["$pageUrl@$maxHeight"]?.let { (t, p) -> if (now - t < 5 * 60_000) return p }
            inflight.getOrPut("$pageUrl@$maxHeight") {
                cacheScope.async {
                    try { loadNow(pageUrl, maxHeight).also { p -> synchronized(recent) { recent["$pageUrl@$maxHeight"] = System.currentTimeMillis() to p } } }
                    finally { synchronized(recent) { inflight.remove("$pageUrl@$maxHeight") } }
                }
            }
        }
        return d.await()
    }

    /** الروابط اتحرقت (يوتيوب رد 403): نمسح النسخة المحفوظة للفيديو ده بكل الجودات عشان load الجاي يجيب روابط جديدة. */
    fun evict(pageUrl: String) {
        synchronized(recent) { recent.keys.removeAll { it.startsWith("$pageUrl@") } }
    }

    private suspend fun loadNow(pageUrl: String, maxHeight: Int): Playable = withContext(Dispatchers.IO) {
        val info = StreamInfo.getInfo(yt, pageUrl)
        val video = info.videoOnlyStreams
            .filter { it.isUrl && it.height in 1..maxHeight }
            .sortedWith(compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> { it.height }
                .thenByDescending { it.format == MediaFormat.MPEG_4 })
            .firstOrNull()
        val audio = info.audioStreams
            .filter { it.isUrl }
            .sortedWith(compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> { it.format == MediaFormat.M4A }
                .thenByDescending { it.averageBitrate })
            .firstOrNull()
        val muxed = info.videoStreams.filter { it.isUrl }.maxByOrNull { it.height }
        val dlVideo = info.videoOnlyStreams
            .filter { it.isUrl && it.format == MediaFormat.MPEG_4 && (it.codec?.startsWith("avc") ?: true) && it.height in 1..1080 }
            .maxByOrNull { it.height }
        val dlAudio = info.audioStreams.filter { it.isUrl && it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
        // 480p و720p (وأعلى جودة لو مفيش منهم): H.264 mp4 عشان اللزق على التليفون من غير إعادة ضغط
        val avc = info.videoOnlyStreams.filter { it.isUrl && it.format == MediaFormat.MPEG_4 && (it.codec?.startsWith("avc") ?: true) && it.height in 1..1080 }
        val opts = listOf(480, 720).mapNotNull { h -> avc.filter { it.height == h }.maxByOrNull { it.bitrate } }
            .ifEmpty { listOfNotNull(avc.maxByOrNull { it.height }) }
            .map { DlOpt(it.height, it.content, it.itagItem?.contentLength ?: -1L) }
        Playable(
            pageUrl = pageUrl,
            title = info.name,
            channel = info.uploaderName ?: "",
            durationSec = info.duration,
            thumb = info.thumbnails.maxByOrNull { it.height }?.url,
            videoUrl = video?.content ?: muxed?.content,
            audioUrl = if (video != null) audio?.content else null,
            hlsUrl = info.hlsUrl?.takeIf { it.isNotEmpty() },
            muxedUrl = muxed?.content,
            related = info.relatedItems.filterIsInstance<StreamInfoItem>().map { it.toItem() },
            channelUrl = info.uploaderUrl?.takeIf { it.isNotEmpty() },
            dlVideoUrl = dlVideo?.content, dlAudioUrl = dlAudio?.content, dlHeight = dlVideo?.height ?: 0,
            dlVideos = opts, dlAudioBytes = dlAudio?.itagItem?.contentLength ?: -1L,
        )
    }

    private val channelCache = HashMap<String, Pair<Long, ChannelPage>>()
    /** نفس صفحة القناة لمدة 15 دقيقة (الاشتراكات بتفتح كل القنوات مرة واحدة). */
    suspend fun channelCached(url: String): ChannelPage {
        val now = System.currentTimeMillis()
        synchronized(channelCache) { channelCache[url]?.let { (t, p) -> if (now - t < 15 * 60_000) return p } }
        return channel(url).also { p -> synchronized(channelCache) { channelCache[url] = System.currentTimeMillis() to p } }
    }

    /** صفحة القناة: الفيديوهات والشورتس (من غير أي إعلانات لأنها مش صفحة ويب). */
    suspend fun channel(url: String): ChannelPage = withContext(Dispatchers.IO) {
        val info = org.schabi.newpipe.extractor.channel.ChannelInfo.getInfo(yt, url)
        fun tab(filter: String) = info.tabs.firstOrNull { filter in it.contentFilters }?.let { h ->
            runCatching { org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo.getInfo(yt, h).relatedItems.filterIsInstance<StreamInfoItem>().map { it.toItem() } }
                .onFailure { android.util.Log.e("Extractor", "channel tab $filter", it) }.getOrDefault(emptyList())
        }.orEmpty()
        ChannelPage(
            url = url,
            name = info.name,
            avatar = info.avatars.maxByOrNull { it.height }?.url,
            subscribers = info.subscriberCount,
            videos = tab(org.schabi.newpipe.extractor.channel.tabs.ChannelTabs.VIDEOS),
            shorts = tab(org.schabi.newpipe.extractor.channel.tabs.ChannelTabs.SHORTS),
        )
    }

    private fun StreamInfoItem.toItem() = VideoItem(
        url = url,
        title = name,
        channel = uploaderName ?: "",
        durationSec = duration,
        views = viewCount,
        thumb = thumbnails.maxByOrNull { it.height }?.url,
        isShort = isShortFormContent,
    )
}
