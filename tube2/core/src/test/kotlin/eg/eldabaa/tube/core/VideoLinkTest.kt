package eg.eldabaa.tube.core

import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class VideoLinkTest {
    private val idChars = ('A'..'Z') + ('a'..'z') + ('0'..'9') + listOf('_', '-')

    @Test fun examples() {
        assertEquals("dQw4w9WgXcQ", VideoLinks.parse("https://youtu.be/dQw4w9WgXcQ?t=42")?.youtubeId)
        assertEquals(42, VideoLinks.parse("https://youtu.be/dQw4w9WgXcQ?t=42")?.startSec)
        assertEquals(90, VideoLinks.parse("youtube.com/watch?v=dQw4w9WgXcQ&t=1m30s")?.startSec)
        assertTrue(VideoLinks.parse("https://m.youtube.com/shorts/dQw4w9WgXcQ")!!.isShort)
        assertEquals(Site.YOUTUBE_MUSIC, VideoLinks.parse("https://music.youtube.com/watch?v=dQw4w9WgXcQ")?.site)
        assertNull(VideoLinks.parse("javascript:alert(1)"))
        assertNull(VideoLinks.parse("https://youtube.com@evil.com/watch?v=dQw4w9WgXcQ"))
        assertNull(VideoLinks.parse("https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ"))
        assertNull(VideoLinks.parse("https://evilyoutube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", VideoLinks.fromShareText("شوف ده «صفير البلبل» https://youtu.be/dQw4w9WgXcQ، جميل")?.youtubeId)
        assertFalse(VideoLinks.parse("https://open.spotify.com/track/abc")!!.site.canDownload)
        assertEquals(Site.TIKTOK, VideoLinks.parse("https://vm.tiktok.com/ZM123/")?.site)
    }

    @Test fun fuzzValidYoutube() = Fuzz.run("روابط يوتيوب صحيحة") { r, _ ->
        val id = (1..11).map { idChars.random(r) }.joinToString("")
        val sec = r.nextLong(0, 20_000)
        val tStr = when (r.nextInt(4)) { 0 -> "$sec"; 1 -> "${sec / 60}m${sec % 60}s"; 2 -> "${sec / 3600}h${sec / 60 % 60}m${sec % 60}s"; else -> "${sec / 60}:${sec % 60}" }
        val scheme = listOf("https://", "http://", "", "HTTPS://")[r.nextInt(4)]
        val host = listOf("www.youtube.com", "youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "www.youtube-nocookie.com")[r.nextInt(6)]
        val short = r.nextInt(5) == 0 && host != "youtu.be"
        val path = when {
            host == "youtu.be" -> "/$id?t=$tStr&si=${r.nextInt()}"
            short -> "/shorts/$id?t=$tStr"
            r.nextBoolean() -> "/watch?feature=share&v=$id&t=$tStr&list=PL${r.nextInt(1000)}"
            else -> "/embed/$id?start=$tStr"
        }
        val url = scheme + host + path
        val text = if (r.nextBoolean()) url else "اتفرج يا عمرو ${"ده ".repeat(r.nextInt(3))}$url ${listOf("", ".", "،", "!").random(r)}"
        val l = (if (text == url) VideoLinks.parse(url) else VideoLinks.fromShareText(text)) ?: throw AssertionError("ما اتقريش: $text")
        check(l.youtubeId == id) { "id غلط: $text → ${l.youtubeId}" }
        check(l.startSec == sec) { "وقت غلط: $text → ${l.startSec} بدل $sec" }
        check(l.url.startsWith("https://")) { "مش https: ${l.url}" }
        check(l.isShort == short) { "شورت غلط: $text" }
    }

    @Test fun fuzzHostileNeverYoutube() = Fuzz.run("روابط خبيثة أو عشوائية ما تتقريش يوتيوب") { r, _ ->
        val id = (1..11).map { idChars.random(r) }.joinToString("")
        val bad = when (r.nextInt(7)) {
            0 -> "https://youtube.com@${r.nextInt()}.evil.com/watch?v=$id"
            1 -> "https://youtube.com.${r.nextInt(1000)}.net/watch?v=$id"
            2 -> "https://x${r.nextInt(1000)}youtube.com/watch?v=$id"
            3 -> "javascript://youtube.com/%0Aalert($id)"
            4 -> "file:///sdcard/youtube.com/$id"
            5 -> "https://yоutube.com/watch?v=$id" // حرف o روسي
            else -> String(CharArray(r.nextInt(0, 60)) { (r.nextInt(32, 0x700)).toChar() })
        }
        val l = VideoLinks.parse(bad)
        check(l == null || (l.site != Site.YOUTUBE && l.site != Site.YOUTUBE_MUSIC)) { "اتقرا يوتيوب: $bad" }
    }

    @Test fun fuzzTimeNeverNegativeOrHuge() = Fuzz.run("قراءة الوقت") { r, _ ->
        val s = String(CharArray(r.nextInt(0, 22)) { "0123456789hms:-xٰ٣".random(r) })
        val v = VideoLinks.parseTime(s)
        check(v in 0..172_800) { "وقت برة الحدود: '$s' → $v" }
    }
}
