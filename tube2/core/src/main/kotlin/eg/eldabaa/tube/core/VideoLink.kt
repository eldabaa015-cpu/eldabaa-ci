package eg.eldabaa.tube.core

/** المواقع الـ16 اللي ليها بلاطات. canDownload=false يعني بيفتح بس. */
enum class Site(val hosts: List<String>, val canDownload: Boolean) {
    YOUTUBE(listOf("youtube.com", "youtu.be", "youtube-nocookie.com"), true),
    YOUTUBE_MUSIC(listOf("music.youtube.com"), true),
    FACEBOOK(listOf("facebook.com", "fb.watch", "fb.com"), true),
    INSTAGRAM(listOf("instagram.com"), true),
    TIKTOK(listOf("tiktok.com"), true),
    X(listOf("x.com", "twitter.com"), true),
    SNAPCHAT(listOf("snapchat.com"), true),
    TELEGRAM(listOf("t.me", "telegram.me"), true),
    SOUNDCLOUD(listOf("soundcloud.com"), true),
    VIMEO(listOf("vimeo.com"), true),
    DAILYMOTION(listOf("dailymotion.com", "dai.ly"), true),
    TWITCH(listOf("twitch.tv"), true),
    PINTEREST(listOf("pinterest.com", "pin.it"), true),
    REDDIT(listOf("reddit.com", "redd.it"), true),
    THREADS(listOf("threads.net", "threads.com"), true),
    SPOTIFY(listOf("spotify.com"), false);
}

data class VideoLink(
    val site: Site,
    val url: String,           // https دايمًا
    val youtubeId: String?,    // 11 حرف لليوتيوب
    val startSec: Long,        // من t= أو start=
    val isShort: Boolean,
)

object VideoLinks {
    private val tokenSplit = Regex("""[\s<>"'«»()\[\]]+""")
    private val idRe = Regex("^[A-Za-z0-9_-]{11}$")

    /** أول رابط صالح في نص المشاركة، أو null. */
    fun fromShareText(text: String): VideoLink? {
        if (text.length > 20_000) return null
        // أي كلمة فيها دومين معروف تتجرب، حتى من غير https:// (زي youtube.com/watch?...)
        for (tok in text.split(tokenSplit)) {
            val t = tok.trimEnd('.', ',', '؟', '،', '!', '?', ':', ';')
            if (t.length < 4 || !t.contains('.')) continue
            parse(t)?.let { return it }
        }
        return null
    }

    fun parse(raw: String): VideoLink? {
        var s = raw.trim()
        if (s.isEmpty() || s.length > 4096 || s.any { it.isWhitespace() || it.code < 0x20 }) return null
        val lower = s.lowercase()
        if (lower.startsWith("http://")) s = "https://" + s.substring(7)
        else if (!lower.startsWith("https://")) {
            if (lower.contains("://") || lower.startsWith("javascript:") || lower.startsWith("intent:")) return null
            s = "https://$s"
        }
        val afterScheme = s.substring(8)
        val hostEnd = afterScheme.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) afterScheme.length else it }
        val authority = afterScheme.substring(0, hostEnd)
        if (authority.contains('@')) return null // منع user@host الخداع
        val host = authority.substringBefore(':').lowercase().trimEnd('.')
        if (host.isEmpty() || !host.all { it.isLetterOrDigit() && it.code < 128 || it == '.' || it == '-' }) return null
        val rest = afterScheme.substring(hostEnd)
        val path = rest.substringBefore('?').substringBefore('#')
        val query = parseQuery(rest.substringAfter('?', "").substringBefore('#'))
        val fragment = rest.substringAfter('#', "")
        val site = siteOf(host) ?: return null
        val url = "https://$host$rest"
        if (site != Site.YOUTUBE && site != Site.YOUTUBE_MUSIC) return VideoLink(site, url, null, 0, false)
        val segs = path.split('/').filter { it.isNotEmpty() }
        var id: String? = null
        var short = false
        when {
            host.endsWith("youtu.be") -> id = segs.firstOrNull()
            segs.firstOrNull() == "watch" -> id = query["v"]
            segs.firstOrNull() in setOf("shorts", "embed", "live", "v", "e") -> { id = segs.getOrNull(1); short = segs[0] == "shorts" }
            else -> id = query["v"]
        }
        if (id == null || !idRe.matches(id)) {
            // قايمة تشغيل أو قناة أو صفحة: نفتحها كصفحة من غير id
            return if (id == null) VideoLink(site, url, null, 0, false) else null
        }
        val t = query["t"] ?: query["start"] ?: fragment.removePrefix("t=").takeIf { fragment.startsWith("t=") }
        val canonical = if (short) "https://www.youtube.com/shorts/$id" else "https://www.youtube.com/watch?v=$id"
        return VideoLink(site, canonical, id, parseTime(t), short)
    }

    fun siteOf(host: String): Site? {
        val h = host.removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        if (h == "music.youtube.com" || host == "music.youtube.com") return Site.YOUTUBE_MUSIC
        return Site.entries.firstOrNull { s -> s.hosts.any { h == it || h.endsWith(".$it") } }
    }

    /** 90, 1m30s, 1h2m3s, 01:30 → ثواني. قيم غلط = 0، والسقف 48 ساعة. */
    fun parseTime(t: String?): Long {
        if (t.isNullOrEmpty() || t.length > 20) return 0
        t.toLongOrNull()?.let { return it.coerceIn(0, 172_800) }
        if (t.contains(':')) {
            val p = t.split(':'); if (p.size > 3 || p.any { it.toLongOrNull() == null }) return 0
            return p.fold(0L) { a, x -> a * 60 + x.toLong() }.coerceIn(0, 172_800)
        }
        val m = Regex("^(?:(\\d{1,3})h)?(?:(\\d{1,4})m)?(?:(\\d{1,6})s?)?$").matchEntire(t) ?: return 0
        val (h, mi, se) = m.destructured
        return ((h.toLongOrNull() ?: 0) * 3600 + (mi.toLongOrNull() ?: 0) * 60 + (se.toLongOrNull() ?: 0)).coerceIn(0, 172_800)
    }

    private fun parseQuery(q: String): Map<String, String> =
        q.split('&').filter { it.contains('=') }.associate { it.substringBefore('=') to it.substringAfter('=') }
}
