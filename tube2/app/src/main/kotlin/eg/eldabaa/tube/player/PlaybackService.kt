package eg.eldabaa.tube.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.common.Player
import android.content.Context
import eg.eldabaa.tube.pure.PureAudioSink
import eg.eldabaa.tube.pure.PureEngine
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import eg.eldabaa.tube.net.Extractor
import eg.eldabaa.tube.net.OkDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future

/** الروابط اللي اتسحبت، محطوطة كـtag على الـMediaItem جوه الخدمة. */
data class StreamTag(val video: String?, val audio: String?, val hls: String?)

/**
 * التشغيل كله هنا: بيكمل والشاشة مقفولة، وفيه تحكم من الإشعار (MediaSession).
 * الواجهة بتبعت رابط الصفحة بس، والخدمة هي اللي بتسحب وتشغّل فورًا بالصوت الأصلي.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val http = OkHttpDataSource.Factory(OkDownloader.instance.client).setUserAgent(OkDownloader.USER_AGENT)
        // DefaultDataSource: بيقرا من النت ومن ملفات التليفون (التحميلات) كمان
        val any = DefaultDataSource.Factory(this, http)
        PureEngine.init(this)
        eg.eldabaa.tube.data.AppSettings.init(this)
        // كل الصوت بيعدّي على PureAudioSink: لو النقي جاهز للجزء ده بيتحط مكان الأصلي
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink? =
                super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)?.let { PureAudioSink(it) }
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(TaggedSourceFactory(any, DefaultMediaSourceFactory(any)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = tellPure(mediaItem)
        })
        session = MediaSession.Builder(this, player).setCallback(Callback()).build()
    }

    /** بنقول لشيل الموسيقى إيه الفيديو الحالي ومنين يجيب صوته. */
    private fun tellPure(item: MediaItem?) {
        val cfg = item?.localConfiguration
        val tag = cfg?.tag as? StreamTag
        val uri = cfg?.uri
        when {
            item == null || cfg == null -> PureEngine.setCurrent(null, null)
            tag != null && tag.hls == null && tag.audio != null -> PureEngine.setCurrent(item.mediaId, tag.audio)
            uri?.scheme == "file" -> uri.path?.let { p -> val f = java.io.File(p); PureEngine.setCurrent("file:$p:${f.length()}:${f.lastModified()}", p) }
            // بث مباشر أو فيديو مالوش صوت منفصل: نقول للمستخدم بالعربي بدل ما يفضل مستني من غير نسبة
            else -> { PureEngine.setCurrent(null, null); PureEngine.noSource() }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        scope.cancel()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    private inner class Callback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = scope.future {
            mediaItems.map { resolve(it) }.toMutableList()
        }
    }

    private suspend fun resolve(item: MediaItem): MediaItem {
        val page = item.requestMetadata.mediaUri?.toString() ?: item.mediaId
        val uri = Uri.parse(page)
        // ملفات على التليفون نفسه (التحميلات) بتشتغل على طول من غير سحب
        if (uri.scheme in setOf("file", "content", "asset")) {
            return MediaItem.Builder().setMediaId(page).setUri(uri).setRequestMetadata(item.requestMetadata)
                .setMediaMetadata(item.mediaMetadata).build()
        }
        val p = Extractor.load(page)
        val main = p.hlsUrl ?: p.videoUrl ?: error("مفيش رابط تشغيل للفيديو ده")
        return MediaItem.Builder()
            .setMediaId(page)
            .setUri(Uri.parse(main))
            .setTag(StreamTag(p.videoUrl, p.audioUrl, p.hlsUrl))
            .setRequestMetadata(item.requestMetadata)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(p.title).setArtist(p.channel)
                    .setArtworkUri(p.thumb?.let(Uri::parse)).build()
            )
            .build()
    }
}

/** فيديو وصوت منفصلين بيتدمجوا في مصدر واحد، والباقي بيروح للمصنع العادي. */
@OptIn(UnstableApi::class)
private class TaggedSourceFactory(
    private val http: DataSource.Factory,
    private val fallback: DefaultMediaSourceFactory,
) : MediaSource.Factory {
    override fun setDrmSessionManagerProvider(p: DrmSessionManagerProvider) = apply { fallback.setDrmSessionManagerProvider(p) }
    override fun setLoadErrorHandlingPolicy(p: LoadErrorHandlingPolicy) = apply { fallback.setLoadErrorHandlingPolicy(p) }
    override fun getSupportedTypes(): IntArray = fallback.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val tag = mediaItem.localConfiguration?.tag as? StreamTag ?: return fallback.createMediaSource(mediaItem)
        if (tag.hls != null) return HlsMediaSource.Factory(http).createMediaSource(mediaItem)
        val video = ProgressiveMediaSource.Factory(http).createMediaSource(mediaItem)
        val audioUrl = tag.audio ?: return video
        val audio = ProgressiveMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(audioUrl))
        return MergingMediaSource(true, video, audio)
    }
}
