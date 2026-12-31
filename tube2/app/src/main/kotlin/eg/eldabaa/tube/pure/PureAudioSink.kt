package eg.eldabaa.tube.pure

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import eg.eldabaa.tube.core.pure.MixRamp
import eg.eldabaa.tube.core.pure.Spleeter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor

/**
 * قبل ما الصوت يوصل للسماعة: لو الجزء ده نقيّه جاهز، بنحط النقي مكان الأصلي (بمزج ناعم 46 مللي ثانية).
 * لو مش جاهز بيعدّي الأصلي زي ما هو. يعني التشغيل عمره ما بيستنى.
 */
@OptIn(UnstableApi::class)
class PureAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var enc = C.ENCODING_INVALID
    private var ch = 0
    private var rate = 0
    private var offsetUs = 0L
    private val ramp = MixRamp(2048)
    private var lastBuf: ByteBuffer? = null
    private var lastPts = Long.MIN_VALUE
    private var gains = FloatArray(4096)
    private var pure = ShortArray(8192)
    private companion object { const val LOOK = 12300L }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        enc = inputFormat.pcmEncoding; ch = inputFormat.channelCount; rate = inputFormat.sampleRate
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        offsetUs = outputStreamOffsetUs
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    override fun flush() { ramp.reset(); lastBuf = null; super.flush() }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (!(buffer === lastBuf && presentationTimeUs == lastPts)) {
            lastBuf = buffer; lastPts = presentationTimeUs
            try { mix(buffer, presentationTimeUs - offsetUs) } catch (e: Throwable) { android.util.Log.w("PureSink", "mix", e) }
        }
        return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
    }

    private fun mix(buffer: ByteBuffer, mediaUs: Long) {
        if (enc != C.ENCODING_PCM_16BIT || ch !in 1..8 || rate <= 0) return
        val step = Spleeter.SR.toDouble() / rate
        val start44 = mediaUs * Spleeter.SR / 1_000_000.0
        PureEngine.playhead44 = start44.toInt().coerceAtLeast(0)
        val t = PureEngine.track
        val want = PureEngine.enabled && t != null
        if (!want && ramp.gain == 0f) return
        val frames = buffer.remaining() / (2 * ch)
        if (frames == 0) return
        if (gains.size < frames) gains = FloatArray(frames)
        val lo = floor(start44).toLong()
        val need = (frames * step).toInt() + 3
        if (pure.size < 2 * need) pure = ShortArray(2 * need)
        if (t != null) t.read(lo, need, pure)
        var curEnd = -1L; var curFrom = Long.MAX_VALUE
        ramp.run(frames, gains) { k ->
            if (!want || t == null) return@run false
            val f = floor(start44 + k * step).toLong()
            // بنبص قدام قد المزج (2048) عشان النزول للأصلي يخلص قبل أي جزء مش جاهز، فالأصلي عمره ما يتخفّض على فراغ
            if (f < curFrom || f + LOOK >= curEnd) { curEnd = t.readyEnd(f); curFrom = f; if (curEnd < 0) curFrom = Long.MAX_VALUE }
            curEnd > f + LOOK || (curEnd >= t.frames && curEnd > f + 1)
        }
        val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val base = buffer.position()
        var full = 0L
        for (k in 0 until frames) {
            val g = gains[k]; if (g == 0f) continue
            if (g == 1f) full++
            val pos = start44 + k * step - lo
            val i0 = floor(pos).toInt(); val fr = (pos - i0).toFloat()
            val i1 = minOf(i0 + 1, need - 1)
            val pl = pure[2 * i0] * (1 - fr) + pure[2 * i1] * fr
            val pr = pure[2 * i0 + 1] * (1 - fr) + pure[2 * i1 + 1] * fr
            for (c in 0 until ch) {
                val idx = base + (k * ch + c) * 2
                val o = b.getShort(idx).toFloat()
                // قنوات زيادة عن الاستريو (5.1): ناخد النقي في النص، مش صفر (الصفر كان بيكتم صوت المنشد)
                val p = when { ch == 1 -> (pl + pr) / 2; c == 0 -> pl; c == 1 -> pr; else -> (pl + pr) / 2 }
                b.putShort(idx, (g * p + (1 - g) * o).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        PureEngine.pureFrames.addAndGet(full)
    }
}
