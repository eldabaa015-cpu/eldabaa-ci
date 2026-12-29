package eg.eldabaa.tube.core

import kotlin.test.*
import eg.eldabaa.tube.core.Fuzz.check

class PlaybackStartTest {
    @Test fun phoneBug_pureNotReady_stillPlays() {
        // لقطة عمرو: النقي مفتوح وجاهز قدامك 0 ثانية → لازم يشغّل بالأصلي
        var s = PlayState()
        for (e in listOf(PlayEvent.PureToggle(true), PlayEvent.StreamReady, PlayEvent.Tick(11.0), PlayEvent.PureReadyUntil(11.0))) s = PlaybackStart.reduce(s, e)
        assertTrue(s.playing); assertEquals(Audio.ORIGINAL, s.audio)
        s = PlaybackStart.reduce(s, PlayEvent.PureReadyUntil(30.0))
        assertEquals(Audio.PURE, s.audio)
    }

    @Test fun fuzzNeverBlocksOnPure() = Fuzz.run("التشغيل مايستناش النقي") { r, _ ->
        var s = PlayState(); var pos = 0.0
        repeat(r.nextInt(1, 80)) {
            val e = when (r.nextInt(10)) {
                0 -> PlayEvent.StreamReady; 1 -> PlayEvent.UserPause; 2 -> PlayEvent.UserPlay
                3 -> PlayEvent.PureToggle(r.nextBoolean()); 4 -> PlayEvent.PureReadyUntil(pos + r.nextDouble(-5.0, 30.0))
                5 -> if (r.nextInt(8) == 0) PlayEvent.PureFailed else PlayEvent.Tick(pos)
                6 -> PlayEvent.NetworkLost; 7 -> PlayEvent.NetworkBack
                else -> { pos += r.nextDouble(0.0, 2.0); PlayEvent.Tick(pos) }
            }
            s = PlaybackStart.reduce(s, e)
            check(s.playing == (s.streamReady && !s.userPaused && s.networkOk)) { "التشغيل اتوقف بسبب النقي: $s" }
            if (s.audio == Audio.PURE) check(s.pureOn && !s.pureFailed && s.pureReadyUntil - s.position >= PlaybackStart.FALLBACK_MARGIN) { "نقي من غير ما يكون جاهز: $s" }
            if (!s.pureOn) check(s.audio == Audio.ORIGINAL && s.notice == null) { "النقي مقفول وفيه أثر: $s" }
        }
    }
}
