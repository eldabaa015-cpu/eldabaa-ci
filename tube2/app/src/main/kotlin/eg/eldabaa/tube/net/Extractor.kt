package eg.eldabaa.tube.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
)

/** السحب جوه التليفون نفسه (قاعدة: السيرفر ما يسحبش من يوتيوب). */
object Extractor {
    private val yt get() = ServiceList.YouTube

    suspend fun search(query: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val ex = yt.getSearchExtractor(query)
        ex.fetchPage()
        ex.initialPage.items.filterIsInstance<StreamInfoItem>().map { it.toItem() }
    }

    suspend fun load(pageUrl: String, maxHeight: Int = 720): Playable = withContext(Dispatchers.IO) {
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
