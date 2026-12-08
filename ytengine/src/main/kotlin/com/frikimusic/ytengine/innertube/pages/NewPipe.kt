package com.frikimusic.ytengine.innertube

import com.frikimusic.ytengine.innertube.models.IpVersion
import com.frikimusic.ytengine.innertube.models.YouTubeClient
import com.frikimusic.ytengine.innertube.models.response.PlayerResponse
import io.ktor.http.URLBuilder
import io.ktor.http.parseQueryString
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo

class NewPipeDownloaderImpl(
    proxy: Proxy?,
    proxyAuth: String? = null,
) : Downloader() {
    private val initialProxy = proxy
    private val initialProxyAuth = proxyAuth
    private val client = OkHttpClient.Builder()
        .dns { hostname -> resolveAddresses(hostname, YouTube.ipVersion) }
        .proxySelector(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> =
                listOf(YouTube.proxy ?: initialProxy ?: Proxy.NO_PROXY)

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
        })
        .proxyAuthenticator { _, response ->
            val authorization = YouTube.proxyAuth ?: initialProxyAuth
            authorization?.let { response.request.newBuilder().header("Proxy-Authorization", it).build() }
                ?: response.request
        }
        .retryOnConnectionFailure(true)
        .build()

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpRequest = request.toOkHttpRequest()
        return client.newCall(httpRequest).execute().use { received ->
            if (received.code == HTTP_TOO_MANY_REQUESTS) {
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            Response(
                received.code,
                received.message,
                received.headers.toMultimap(),
                received.body?.string().orEmpty(),
                received.request.url.toString(),
            )
        }
    }

    private fun Request.toOkHttpRequest(): okhttp3.Request {
        val builder = okhttp3.Request.Builder()
            .url(url())
            .method(httpMethod(), dataToSend()?.toRequestBody())
            .header("User-Agent", YouTubeClient.USER_AGENT_WEB)

        YouTube.cookie?.let { builder.header("Cookie", it) }
        headers().forEach { (name, values) ->
            if (values.isEmpty()) return@forEach
            builder.removeHeader(name)
            values.forEach { headerValue -> builder.addHeader(name, headerValue) }
        }
        return builder.build()
    }

    private fun resolveAddresses(hostname: String, mode: IpVersion): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        val selected = when (mode) {
            IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>()
            IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>()
            IpVersion.AUTO -> addresses
        }
        return selected.ifEmpty { addresses }
    }

    private companion object {
        const val HTTP_TOO_MANY_REQUESTS = 429
    }
}

class NewPipeUtils(downloader: Downloader) {
    init {
        NewPipe.init(downloader)
    }

    fun getSignatureTimestamp(videoId: String): Result<Int> =
        runCatching { YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId) }

    fun getStreamUrl(
        format: PlayerResponse.StreamingData.Format,
        videoId: String,
    ): String? = runCatching {
        val sourceUrl = format.url ?: format.signatureCipher?.let { decodeCipher(it, videoId) }
            ?: throw ParsingException("Could not find format url")
        YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, sourceUrl)
    }.getOrNull()

    private fun decodeCipher(cipher: String, videoId: String): String {
        val parameters = parseQueryString(cipher)
        val signature = parameters["s"] ?: throw ParsingException("Could not parse cipher signature")
        val signatureParameter = parameters["sp"] ?: throw ParsingException("Could not parse cipher signature parameter")
        val destination = parameters["url"]?.let(::URLBuilder)
            ?: throw ParsingException("Could not parse cipher url")
        destination.parameters[signatureParameter] =
            YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, signature)
        return destination.toString()
    }
}

object NewPipeExtractor {
    @Volatile
    private var utils: NewPipeUtils? = null

    @Synchronized
    fun init() {
        if (utils != null) return
        val downloader = NewPipeDownloaderImpl(YouTube.proxy, YouTube.proxyAuth)
        utils = NewPipeUtils(downloader)
    }

    fun getSignatureTimestamp(videoId: String): Result<Int> =
        initializedUtils().getSignatureTimestamp(videoId)

    fun getStreamUrl(format: PlayerResponse.StreamingData.Format, videoId: String): String? =
        initializedUtils().getStreamUrl(format, videoId)

    fun newPipePlayer(videoId: String): List<Pair<Int, String>> {
        init()
        val info = runCatching {
            StreamInfo.getInfo(NewPipe.getService(SERVICE_YOUTUBE), WATCH_URL + videoId)
        }.getOrElse { return emptyList() }

        return (info.audioStreams + info.videoStreams + info.videoOnlyStreams)
            .mapNotNull { stream -> stream.toItagUrl() }
    }

    private fun initializedUtils(): NewPipeUtils {
        init()
        return checkNotNull(utils)
    }

    private fun Stream.toItagUrl(): Pair<Int, String>? {
        val itag = itagItem?.id ?: return null
        val contentUrl = content ?: return null
        return itag to contentUrl
    }

    private const val SERVICE_YOUTUBE = 0
    private const val WATCH_URL = "https://www.youtube.com/watch?v="
}
