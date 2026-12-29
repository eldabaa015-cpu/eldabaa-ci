package eg.eldabaa.tube.net

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.util.concurrent.TimeUnit

/** كل طلبات السحب بتعدي من هنا، HTTPS بس. */
class OkDownloader private constructor(val client: OkHttpClient) : Downloader() {
    override fun execute(request: Request): Response {
        val url = request.url()
        require(url.startsWith("https://")) { "رابط مش آمن" }
        val body = request.dataToSend()?.toRequestBody()
        val b = okhttp3.Request.Builder().url(url).method(request.httpMethod(), body)
            .header("User-Agent", USER_AGENT)
        request.headers().forEach { (k, vs) -> b.removeHeader(k); vs.forEach { v -> b.addHeader(k, v) } }
        client.newCall(b.build()).execute().use { r ->
            if (r.code == 429) throw ReCaptchaException("يوتيوب طالب تأكيد", url)
            return Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
        }
    }

    companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
        val instance: OkDownloader by lazy {
            OkDownloader(
                OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .build()
            )
        }
    }
}
