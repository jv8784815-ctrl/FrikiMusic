package com.frikimusic.ytengine.innertube

import com.frikimusic.ytengine.innertube.models.Context
import com.frikimusic.ytengine.innertube.models.MediaInfo
import com.frikimusic.ytengine.innertube.models.ReturnYouTubeDislikeResponse
import com.frikimusic.ytengine.innertube.models.YouTubeClient
import com.frikimusic.ytengine.innertube.models.YouTubeLocale
import com.frikimusic.ytengine.innertube.models.body.*
import com.frikimusic.ytengine.innertube.models.response.NextResponse
import com.frikimusic.ytengine.innertube.utils.parseCookieString
import com.frikimusic.ytengine.innertube.utils.sha1
import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import java.io.IOException
import java.net.Proxy
import java.util.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.delay
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json


@OptIn(ExperimentalEncodingApi::class)
class InnerTube {
  private var httpClient = createClient()

  var locale =
    YouTubeLocale(gl = Locale.getDefault().country, hl = Locale.getDefault().toLanguageTag())
  var visitorData: String? = null
  var dataSyncId: String? = null
  var cookie: String? = null
    set(value) {
      field = value
      cookieMap = if (value == null) emptyMap() else parseCookieString(value)
    }

  private var cookieMap = emptyMap<String, String>()

  var proxy: Proxy? = null
    set(value) {
      field = value
      httpClient.close()
      httpClient = createClient()
    }

  var proxyAuth: String? = null

  var useLoginForBrowse: Boolean = false
  var ipVersion: com.frikimusic.ytengine.innertube.models.IpVersion = com.frikimusic.ytengine.innertube.models.IpVersion.AUTO

  @OptIn(ExperimentalSerializationApi::class)
  private fun createClient() =
    HttpClient(OkHttp) {
      expectSuccess = true

      install(ContentNegotiation) {
        json(
          Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
          }
        )
      }

      install(ContentEncoding) {
        gzip(0.9F)
        deflate(0.8F)
      }

      
      engine {
        config {
          
          connectionPool(
            okhttp3.ConnectionPool(
              10, 
              5, 
              java.util.concurrent.TimeUnit.MINUTES
            )
          )

          
          connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
          readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
          writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)

          
          protocols(listOf(okhttp3.Protocol.HTTP_2, okhttp3.Protocol.HTTP_1_1))

          
          retryOnConnectionFailure(true)

          
          cache(
            okhttp3.Cache(
              directory = java.io.File(System.getProperty("java.io.tmpdir"), "http_cache"),
              maxSize = 50L * 1024L * 1024L 
            )
          )

          
          this@InnerTube.proxy?.let { proxyConfig -> proxy(proxyConfig) }

          
          this@InnerTube.proxyAuth?.let { auth ->
            proxyAuthenticator { _, response ->
              response.request.newBuilder().header("Proxy-Authorization", auth).build()
            }
          }
        }
      }

      
      install(HttpTimeout) {
        requestTimeoutMillis = 60000
        connectTimeoutMillis = 30000
        socketTimeoutMillis = 60000
      }

      defaultRequest {
        url(YouTubeClient.API_URL_YOUTUBE_MUSIC)
        header("Accept", "application/json")
        
        
        header("Accept-Language", "${locale.hl},${locale.gl};q=0.9,en;q=0.8")
        header("Cache-Control", "no-cache")
      }
    }

  private fun HttpRequestBuilder.ytClient(client: YouTubeClient, setLogin: Boolean = false) {
    contentType(ContentType.Application.Json)
    headers {
      append("X-Goog-Api-Format-Version", "1")
      append(
        "X-YouTube-Client-Name",
        client.clientId 
      )
      append("X-YouTube-Client-Version", client.clientVersion)
      append("X-Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      append("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
      
      
      
      
      
      
      
      visitorData?.let { append("X-Goog-Visitor-Id", it) }
      if (setLogin && client.loginSupported) {
        cookie?.let { cookie ->
          append("cookie", cookie)
          if ("SAPISID" !in cookieMap) return@let
          val currentTime = System.currentTimeMillis() / 1000
          val sapisidHash =
            sha1("$currentTime ${cookieMap["SAPISID"]} ${YouTubeClient.ORIGIN_YOUTUBE_MUSIC}")
          append("Authorization", "SAPISIDHASH ${currentTime}_${sapisidHash}")
        }
      }
    }
    userAgent(client.userAgent)
    parameter("prettyPrint", false)
  }

  private fun requestContext(client: YouTubeClient) =
    client.toContext(locale, visitorData, dataSyncId)

  private suspend inline fun <reified Payload : Any> postJson(
    client: YouTubeClient,
    endpoint: String,
    payload: Payload,
    setLogin: Boolean = false,
  ) = withRetry {
    httpClient.post(endpoint) {
      ytClient(client, setLogin)
      setBody(payload)
    }
  }

  private suspend fun updateLike(
    client: YouTubeClient,
    target: LikeBody.Target,
    liked: Boolean,
  ) = postJson(
    client = client,
    endpoint = if (liked) "like/like" else "like/removelike",
    payload = LikeBody(requestContext(client), target),
    setLogin = true,
  )

  private suspend fun updateSubscription(
    client: YouTubeClient,
    channelId: String,
    subscribed: Boolean,
  ) = postJson(
    client = client,
    endpoint = if (subscribed) "subscription/subscribe" else "subscription/unsubscribe",
    payload = SubscribeBody(channelIds = listOf(channelId), context = requestContext(client)),
    setLogin = true,
  )

  private suspend fun editPlaylist(
    client: YouTubeClient,
    playlistId: String,
    vararg actions: Action,
  ) = postJson(
    client = client,
    endpoint = "browse/edit_playlist",
    payload = EditPlaylistBody(requestContext(client), playlistId, actions.toList()),
    setLogin = true,
  )

  




  private suspend fun <T> withRetry(
    maxAttempts: Int = 3,
    initialDelay: Long = 500L,
    factor: Double = 2.0,
    block: suspend () -> T,
  ): T {
    var currentDelay = initialDelay
    var attempt = 0
    while (true) {
      try {
        return block()
      } catch (e: IOException) {
        attempt++
        if (attempt >= maxAttempts) throw e
        delay(currentDelay)
        currentDelay = (currentDelay * factor).toLong()
      }
    }
  }

  suspend fun search(
    client: YouTubeClient,
    query: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean? = null,
  ) = withRetry {
    
    
    
    
    val effectiveLogin = (setLogin ?: useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post("search") {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        SearchBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          query = query,
          params = params
        )
      )
      parameter("continuation", continuation)
      parameter("ctoken", continuation)
    }
  }

  suspend fun player(
    client: YouTubeClient,
    videoId: String,
    playlistId: String?,
    signatureTimestamp: Int?,
    poToken: String? = null,
  ) = withRetry {
    httpClient.post("player") {
      ytClient(client, setLogin = true)
      setBody(
        PlayerBody(
          
          context =
            client.toContext(locale, visitorData, dataSyncId).let {
              if (client.isEmbedded) {
                it.copy(
                  thirdParty =
                    Context.ThirdParty(embedUrl = "https://www.youtube.com/watch?v=${videoId}")
                )
              } else it
            },
          videoId = videoId,
          playlistId = playlistId,
          playbackContext =
            if (client.useSignatureTimestamp && signatureTimestamp != null) {
              PlayerBody.PlaybackContext(
                PlayerBody.PlaybackContext.ContentPlaybackContext(signatureTimestamp)
              )
            } else null,
          serviceIntegrityDimensions =
            if (client.useWebPoTokens && poToken != null) {
              PlayerBody.ServiceIntegrityDimensions(poToken)
            } else null,
        )
      )
    }
  }

  suspend fun registerPlayback(
    url: String,
    cpn: String,
    playlistId: String?,
    client: YouTubeClient = YouTubeClient.WEB_REMIX,
  ) = withRetry {
    httpClient.get(url) {
      ytClient(client, true)
      parameter("ver", "2")
      parameter("c", client.clientName)
      parameter("cpn", cpn)

      if (playlistId != null) {
        parameter("list", playlistId)
        parameter("referrer", "https://music.youtube.com/playlist?list=$playlistId")
      }
    }
  }

  suspend fun browse(
    client: YouTubeClient,
    browseId: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean = false,
  ) = withRetry {
    val effectiveLogin = (setLogin || useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post("browse") {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        BrowseBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          browseId = browseId,
          params = params,
          continuation = continuation
        )
      )
    }
  }

  suspend fun next(
    client: YouTubeClient,
    videoId: String?,
    playlistId: String?,
    playlistSetVideoId: String?,
    index: Int?,
    params: String?,
    continuation: String? = null,
  ) = withRetry {
    httpClient.post("next") {
      ytClient(client, setLogin = true)
      setBody(
        NextBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          videoId = videoId,
          playlistId = playlistId,
          playlistSetVideoId = playlistSetVideoId,
          index = index,
          params = params,
          continuation = continuation
        )
      )
    }
  }

  suspend fun feedback(client: YouTubeClient, tokens: List<String>) =
    postJson(
      client = client,
      endpoint = "feedback",
      payload = FeedbackBody(requestContext(client), tokens),
      setLogin = true,
    )

  suspend fun getSearchSuggestions(
    client: YouTubeClient,
    input: String,
  ) = postJson(
    client = client,
    endpoint = "music/get_search_suggestions",
    payload = GetSearchSuggestionsBody(
      context = client.toContext(locale, visitorData, null),
      input = input,
    ),
  )

  suspend fun getQueue(
    client: YouTubeClient,
    videoIds: List<String>?,
    playlistId: String?,
  ) = postJson(
    client = client,
    endpoint = "music/get_queue",
    payload = GetQueueBody(
      context = client.toContext(locale, visitorData, null),
      videoIds = videoIds,
      playlistId = playlistId,
    ),
  )

  suspend fun getTranscript(
    client: YouTubeClient,
    videoId: String,
  ) = withRetry {
    httpClient.post("https://music.youtube.com/youtubei/v1/get_transcript") {
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      headers { append("Content-Type", "application/json") }
      setBody(
        GetTranscriptBody(
          context = client.toContext(locale, null, null),
          params = Base64.Default.encode("\n{11.toChar()}$videoId".encodeToByteArray())
        )
      )
    }
  }

  suspend fun getSwJsData() = withRetry { httpClient.get("https://music.youtube.com/sw.js_data") }

  suspend fun accountMenu(client: YouTubeClient) =
    postJson(
      client = client,
      endpoint = "account/account_menu",
      payload = AccountMenuBody(requestContext(client)),
      setLogin = true,
    )

  suspend fun likeVideo(
    client: YouTubeClient,
    videoId: String,
  ) = updateLike(client, LikeBody.Target.VideoTarget(videoId), liked = true)

  suspend fun unlikeVideo(
    client: YouTubeClient,
    videoId: String,
  ) = updateLike(client, LikeBody.Target.VideoTarget(videoId), liked = false)

  suspend fun subscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) = updateSubscription(client, channelId, subscribed = true)

  suspend fun unsubscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) = updateSubscription(client, channelId, subscribed = false)

  suspend fun likePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) = updateLike(client, LikeBody.Target.PlaylistTarget(playlistId), liked = true)

  suspend fun unlikePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) = updateLike(client, LikeBody.Target.PlaylistTarget(playlistId), liked = false)

  suspend fun addToPlaylist(
    client: YouTubeClient,
    playlistId: String,
    videoId: String,
  ) = editPlaylist(
    client,
    playlistId.removePrefix("VL"),
    Action.AddVideoAction(addedVideoId = videoId),
  )

  suspend fun addPlaylistToPlaylist(
    client: YouTubeClient,
    playlistId: String,
    addPlaylistId: String,
  ) = editPlaylist(
    client,
    playlistId.removePrefix("VL"),
    Action.AddPlaylistAction(addedFullListId = addPlaylistId),
  )

  suspend fun removeFromPlaylist(
    client: YouTubeClient,
    playlistId: String,
    videoId: String,
    setVideoId: String,
  ) = editPlaylist(
    client,
    playlistId.removePrefix("VL"),
    Action.RemoveVideoAction(removedVideoId = videoId, setVideoId = setVideoId),
  )

  suspend fun moveSongPlaylist(
    client: YouTubeClient,
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) = editPlaylist(
    client,
    playlistId,
    Action.MoveVideoAction(
      movedSetVideoIdSuccessor = successorSetVideoId,
      setVideoId = setVideoId,
    ),
  )

  suspend fun createPlaylist(
    client: YouTubeClient,
    title: String,
  ) = postJson(
    client = client,
    endpoint = "playlist/create",
    payload = CreatePlaylistBody(requestContext(client), title),
    setLogin = true,
  )

  suspend fun renamePlaylist(
    client: YouTubeClient,
    playlistId: String,
    name: String,
  ) = editPlaylist(client, playlistId, Action.RenamePlaylistAction(playlistName = name))

  suspend fun getUploadCustomThumbnailLink(client: YouTubeClient, contentLength: Int) = withRetry {
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
      }
    }
  }

  suspend fun uploadCustomThumbnail(
    client: YouTubeClient,
    uploadId: String,
    image: ByteArray,
  ) = withRetry {
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      parameter("upload_id", uploadId)
      parameter("upload_protocol", "resumable")
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
      }
      setBody(image)
    }
  }

  suspend fun setThumbnailPlaylist(
    client: YouTubeClient,
    playlistId: String,
    blobId: String,
  ) = editPlaylist(
    client,
    playlistId,
    Action.SetCustomThumbnailAction(
      addedCustomThumbnail = Action.SetCustomThumbnailAction.AddedCustomThumbnail(
        playlistScottyEncryptedBlobId = blobId,
      ),
    ),
  )

  suspend fun removeThumbnailPlaylist(client: YouTubeClient, playlistId: String) =
    editPlaylist(client, playlistId, Action.RemoveCustomThumbnailAction())

  suspend fun deletePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) = postJson(
    client = client,
    endpoint = "playlist/delete",
    payload = PlaylistDeleteBody(requestContext(client), playlistId),
    setLogin = true,
  )

  private suspend fun returnYouTubeDislike(videoId: String) = withRetry {
    httpClient.get("https://returnyoutubedislikeapi.com/Votes?videoId=$videoId") {
      contentType(ContentType.Application.Json)
    }
  }

  



  suspend fun initSongUpload(filename: String, contentLength: Long) = withRetry {
    val authUser = "0"
    httpClient.post("https://upload.youtube.com/upload/usermusic/http?authuser=$authUser") {
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
        append("X-Goog-AuthUser", authUser)
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        cookie?.let { cookie ->
          append("cookie", cookie)
          if ("SAPISID" !in cookieMap) return@let
          val currentTime = System.currentTimeMillis() / 1000
          val sapisidHash =
            sha1("$currentTime ${cookieMap["SAPISID"]} ${YouTubeClient.ORIGIN_YOUTUBE_MUSIC}")
          append("Authorization", "SAPISIDHASH ${currentTime}_${sapisidHash}")
        }
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody("filename=$filename")
    }
  }

  
  suspend fun uploadSongData(
    uploadUrl: String,
    data: ByteArray,
    onProgress: ((Float) -> Unit)? = null
  ) = withRetry {
    httpClient.post(uploadUrl) {
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
        append("X-Goog-AuthUser", "0")
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        cookie?.let { cookie ->
          append("cookie", cookie)
          if ("SAPISID" !in cookieMap) return@let
          val currentTime = System.currentTimeMillis() / 1000
          val sapisidHash =
            sha1("$currentTime ${cookieMap["SAPISID"]} ${YouTubeClient.ORIGIN_YOUTUBE_MUSIC}")
          append("Authorization", "SAPISIDHASH ${currentTime}_${sapisidHash}")
        }
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody(data)
      onUpload { bytesSentTotal, contentLength ->
        contentLength?.let { onProgress?.invoke(bytesSentTotal.toFloat() / it.toFloat()) }
      }
    }
  }

  
  suspend fun deletePrivatelyOwnedEntity(entityId: String) = withRetry {
    val context = YouTubeClient.WEB_REMIX.toContext(locale, visitorData, null)
    val requestBody = """{"context":${Json.encodeToString(context)},"entityId":"$entityId"}"""
    httpClient.post("https://music.youtube.com/youtubei/v1/music/delete_privately_owned_entity") {
      contentType(ContentType.Application.Json)
      headers {
        append("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        cookie?.let { cookie ->
          append("cookie", cookie)
          if ("SAPISID" !in cookieMap) return@let
          val currentTime = System.currentTimeMillis() / 1000
          val sapisidHash =
            sha1("$currentTime ${cookieMap["SAPISID"]} ${YouTubeClient.ORIGIN_YOUTUBE_MUSIC}")
          append("Authorization", "SAPISIDHASH ${currentTime}_${sapisidHash}")
        }
      }
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      parameter("prettyPrint", false)
      setBody(requestBody)
    }
  }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatching {
    val response =
      next(client = YouTubeClient.WEB, videoId, null, null, null, null, null).body<NextResponse>()

    val baseForInfo =
      response.contents.twoColumnWatchNextResults
        ?.results
        ?.results
        ?.content
        ?.find { it?.videoSecondaryInfoRenderer != null }
        ?.videoSecondaryInfoRenderer

    val baseForTitle =
      response.contents.twoColumnWatchNextResults
        ?.results
        ?.results
        ?.content
        ?.find { it?.videoPrimaryInfoRenderer != null }
        ?.videoPrimaryInfoRenderer

    val returnYouTubeDislikeResponse =
      returnYouTubeDislike(videoId).body<ReturnYouTubeDislikeResponse>()

    return@runCatching MediaInfo(
      videoId = videoId,
      title = baseForTitle?.title?.runs?.firstOrNull()?.text,
      author = baseForInfo?.owner?.videoOwnerRenderer?.title?.runs?.firstOrNull()?.text,
      authorId =
        baseForInfo?.owner?.videoOwnerRenderer?.navigationEndpoint?.browseEndpoint?.browseId,
      authorThumbnail =
        baseForInfo
          ?.owner
          ?.videoOwnerRenderer
          ?.thumbnail
          ?.thumbnails
          ?.find { it.height == 48 }
          ?.url
          ?.replace("s48", "s960"),
      description = baseForInfo?.attributedDescription?.content,
      subscribers =
        baseForInfo
          ?.owner
          ?.videoOwnerRenderer
          ?.subscriberCountText
          ?.simpleText
          ?.split(" ")
          ?.firstOrNull(),
      uploadDate = baseForTitle?.dateText?.simpleText,
      viewCount = returnYouTubeDislikeResponse.viewCount,
      like = returnYouTubeDislikeResponse.likes,
      dislike = returnYouTubeDislikeResponse.dislikes,
    )
  }
}
