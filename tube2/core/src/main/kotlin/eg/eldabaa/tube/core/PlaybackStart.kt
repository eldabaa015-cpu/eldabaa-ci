package eg.eldabaa.tube.core

/**
 * قاعدة عمرو 18: التشغيل بالصوت الأصلي يبدأ أول ما الفيديو يجهز، ومايستناش النقي أبدًا.
 * النقي بيتبدّل عليه بس لما يبقى جاهز قدام موضع التشغيل بهامش كافي.
 */
enum class Audio { ORIGINAL, PURE }

sealed interface PlayEvent {
    data object StreamReady : PlayEvent
    data object UserPause : PlayEvent
    data object UserPlay : PlayEvent
    data class PureToggle(val on: Boolean) : PlayEvent
    data class PureReadyUntil(val sec: Double) : PlayEvent   // النقي جاهز لحد الثانية دي
    data object PureFailed : PlayEvent
    data class Tick(val positionSec: Double) : PlayEvent
    data object NetworkLost : PlayEvent
    data object NetworkBack : PlayEvent
}

data class PlayState(
    val streamReady: Boolean = false,
    val userPaused: Boolean = false,
    val networkOk: Boolean = true,
    val pureOn: Boolean = false,
    val pureReadyUntil: Double = 0.0,
    val pureFailed: Boolean = false,
    val position: Double = 0.0,
    val audio: Audio = Audio.ORIGINAL,
    val notice: String? = null,
) {
    val playing: Boolean get() = streamReady && !userPaused && networkOk
}

object PlaybackStart {
    const val SWITCH_MARGIN = 3.0   // النقي لازم يبقى جاهز 3 ث قدام
    const val FALLBACK_MARGIN = 0.5 // لو الهامش قل عن نص ثانية نرجع للأصلي من غير وقف

    fun reduce(s: PlayState, e: PlayEvent): PlayState {
        val n = when (e) {
            PlayEvent.StreamReady -> s.copy(streamReady = true)
            PlayEvent.UserPause -> s.copy(userPaused = true)
            PlayEvent.UserPlay -> s.copy(userPaused = false)
            is PlayEvent.PureToggle -> if (e.on) s.copy(pureOn = true, pureFailed = false) else s.copy(pureOn = false, pureReadyUntil = 0.0)
            is PlayEvent.PureReadyUntil -> if (s.pureOn) s.copy(pureReadyUntil = maxOf(s.pureReadyUntil, e.sec)) else s
            PlayEvent.PureFailed -> s.copy(pureFailed = true, pureReadyUntil = 0.0)
            is PlayEvent.Tick -> s.copy(position = maxOf(0.0, e.positionSec))
            PlayEvent.NetworkLost -> s.copy(networkOk = false)
            PlayEvent.NetworkBack -> s.copy(networkOk = true)
        }
        return chooseAudio(n)
    }

    private fun chooseAudio(s: PlayState): PlayState {
        if (!s.pureOn) return s.copy(audio = Audio.ORIGINAL, notice = null)
        if (s.pureFailed) return s.copy(audio = Audio.ORIGINAL, notice = "النقي وقف، الفيديو مكمل بالصوت الأصلي")
        val ahead = s.pureReadyUntil - s.position
        val audio = when {
            s.audio == Audio.PURE && ahead >= FALLBACK_MARGIN -> Audio.PURE
            ahead >= SWITCH_MARGIN -> Audio.PURE
            else -> Audio.ORIGINAL
        }
        val notice = if (audio == Audio.ORIGINAL) "النقي بيجهز، الصوت الأصلي شغال لحد ما يخلص" else null
        return s.copy(audio = audio, notice = notice)
    }
}
