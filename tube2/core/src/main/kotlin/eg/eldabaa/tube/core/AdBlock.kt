package eg.eldabaa.tube.core

/**
 * حجب الإعلانات والتتبع جوه متصفح المواقع: قايمة ثابتة بمواقع الإعلانات المعروفة.
 * الحجب بالنهاية بس (الموقع نفسه أو أي حاجة تحته)، مش لو الكلمة جت في نص الاسم.
 * المواقع الأساسية (يوتيوب، فيسبوك، صور وفيديوهات الاتنين...) عمرها ما تتحجب نفسها.
 */
object AdBlock {
    /** كل اسم هنا بيتحجب هو وأي حاجة تحته (ads.x.doubleclick.net مثلًا). */
    val HOSTS: Set<String> = setOf(
        // جوجل إعلانات
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
        "googletagmanager.com", "google-analytics.com", "2mdn.net", "adsense.com",
        "ads.youtube.com", "pagead2.googlesyndication.com",
        // فيسبوك إعلانات وتتبع (مش فيسبوك نفسه)
        "an.facebook.com", "pixel.facebook.com",
        // شبكات إعلانات
        "adnxs.com", "taboola.com", "outbrain.com", "criteo.com", "criteo.net", "amazon-adsystem.com",
        "adsrvr.org", "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com",
        "moatads.com", "adform.net", "smartadserver.com", "yieldmo.com", "33across.com",
        "sharethrough.com", "teads.tv", "media.net", "bidswitch.net", "advertising.com",
        "adcolony.com", "applovin.com", "unityads.unity3d.com", "popads.net", "propellerads.com",
        "exoclick.com", "adcash.com", "mgid.com", "revcontent.com", "zedo.com", "serving-sys.com",
        // تتبع
        "scorecardresearch.com", "quantserve.com", "analytics.tiktok.com", "hotjar.com", "mixpanel.com",
    )

    /** المواقع دي نفسها عمرها ما تتحجب؛ اللي تحتها يتحجب بس لو مكتوب بالاسم في HOSTS. */
    val NEVER: Set<String> = setOf(
        "youtube.com", "m.youtube.com", "www.youtube.com", "music.youtube.com", "youtu.be",
        "googlevideo.com", "ytimg.com", "i.ytimg.com", "ggpht.com",
        "facebook.com", "m.facebook.com", "www.facebook.com", "web.facebook.com", "fb.watch", "fbcdn.net",
        "instagram.com", "cdninstagram.com", "tiktok.com", "google.com", "accounts.google.com",
        "googleapis.com", "gstatic.com",
    )

    init {
        // ضمان: ولا اسم في القايمة يساوي موقع أساسي أو يكون فوقه
        for (n in NEVER) for (h in HOSTS) require(n != h && !n.endsWith(".$h")) { "AdBlock: $h بيحجب $n" }
    }

    private val TLD = Regex("[a-z]{2,6}")

    /** الاسم مقفول؟ null أو فاضي أو IP = لأ. */
    fun isBlocked(host: String?): Boolean {
        if (host.isNullOrEmpty()) return false
        val h = host.lowercase().trimEnd('.')
        if (h.isEmpty() || h in NEVER || h.contains(':') || h.contains('/')) return false
        if (h in HOSTS) return true
        var i = h.indexOf('.')
        while (i >= 0) {
            if (h.substring(i + 1) in HOSTS) return true
            i = h.indexOf('.', i + 1)
        }
        return isAdserviceGoogle(h)
    }

    /** adservice.google.* : adservice.google.com أو adservice.google.com.eg وأي حاجة تحتهم. */
    private fun isAdserviceGoogle(h: String): Boolean {
        val labels = h.split('.')
        for (k in 0 until labels.size - 2) {
            if (labels[k] != "adservice" || labels[k + 1] != "google") continue
            val tail = labels.subList(k + 2, labels.size)
            if (tail.size in 1..2 && tail.all { TLD.matches(it) }) return true
        }
        return false
    }
}
