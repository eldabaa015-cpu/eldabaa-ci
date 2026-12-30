package eg.eldabaa.tube.pure

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import eg.eldabaa.tube.core.pure.MaskNet
import java.nio.FloatBuffer

/** موديل Spleeter جوه التطبيق (assets/spleeter). مفيش سيرفر ولا مفتاح. */
class OrtNet(ctx: Context, threads: Int) : MaskNet, AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(threads) }
    private val v = env.createSession(ctx.assets.open("spleeter/vocals.fp16.onnx").use { it.readBytes() }, opts)
    private val a = env.createSession(ctx.assets.open("spleeter/accompaniment.fp16.onnx").use { it.readBytes() }, opts)

    private fun run(s: OrtSession, x: FloatArray): FloatArray =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(2, 1, 512, 1024)).use { t ->
            s.run(mapOf("x" to t)).use { res ->
                val fb = (res[0] as OnnxTensor).floatBuffer
                FloatArray(fb.remaining()).also { fb.get(it) }
            }
        }

    override fun vocals(x: FloatArray) = run(v, x)
    override fun accompaniment(x: FloatArray) = run(a, x)
    override fun close() { v.close(); a.close() }

    companion object {
        fun available(ctx: Context) = runCatching { ctx.assets.list("spleeter")?.contains("vocals.fp16.onnx") == true }.getOrDefault(false)
    }
}
