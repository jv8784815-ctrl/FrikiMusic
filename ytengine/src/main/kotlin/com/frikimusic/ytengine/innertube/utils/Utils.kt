package com.frikimusic.ytengine.innertube.utils

import com.frikimusic.ytengine.innertube.YouTube
import com.frikimusic.ytengine.innertube.pages.LibraryPage
import com.frikimusic.ytengine.innertube.pages.PlaylistPage
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

private const val PAGE_LIMIT = 50
private const val EMPTY_PAGE_LIMIT = 2
private val HEX = "0123456789abcdef".toCharArray()

private fun <T> Result<T>.propagateCancellation(): Result<T> = also {
    val cause = exceptionOrNull()
    if (cause is CancellationException) throw cause
}

@JvmName("completedLibrary")
suspend fun Result<PlaylistPage>.completed(): Result<PlaylistPage> = runCatching {
    val firstPage = getOrThrow()
    val allSongs = collectPages(
        first = firstPage.songs,
        cursor = firstPage.songsContinuation,
        nextPage = YouTube::playlistContinuation,
        pageItems = { it.songs },
        pageCursor = { it.continuation },
        failureMessage = "Pagination failed while completing playlist",
    ).getOrThrow()
    PlaylistPage(
        playlist = firstPage.playlist,
        songs = allSongs,
        songsContinuation = null,
        continuation = firstPage.continuation,
    )
}.propagateCancellation()

@JvmName("completedPlaylist")
suspend fun Result<LibraryPage>.completed(): Result<LibraryPage> = runCatching {
    val firstPage = getOrThrow()
    val allItems = collectPages(
        first = firstPage.items,
        cursor = firstPage.continuation,
        nextPage = YouTube::libraryContinuation,
        pageItems = { it.items },
        pageCursor = { it.continuation },
        failureMessage = "Pagination failed while completing library page",
    ).getOrThrow()
    LibraryPage(items = allItems, continuation = null)
}.propagateCancellation()

private suspend fun <Item, Page> collectPages(
    first: List<Item>,
    cursor: String?,
    nextPage: suspend (String) -> Result<Page>,
    pageItems: (Page) -> List<Item>,
    pageCursor: (Page) -> String?,
    failureMessage: String,
): Result<List<Item>> = runCatching {
    val collected = first.toMutableList()
    val visited = HashSet<String>()
    var token = cursor
    var requestCount = 0
    var emptyCount = 0

    while (token != null && requestCount < PAGE_LIMIT) {
        if (!visited.add(token)) break
        requestCount++

        val result = nextPage(token).getOrElse { failure ->
            if (failure is CancellationException) throw failure
            throw IllegalStateException(failureMessage, failure)
        }
        val additions = pageItems(result)
        if (additions.isEmpty()) {
            emptyCount++
            if (emptyCount >= EMPTY_PAGE_LIMIT) break
        } else {
            collected.addAll(additions)
            emptyCount = 0
        }
        token = pageCursor(result)
    }
    collected
}.propagateCancellation()

fun ByteArray.toHex(): String = buildString(size * 2) {
    for (byte in this@toHex) {
        val value = byte.toInt() and 0xff
        append(HEX[value ushr 4])
        append(HEX[value and 0x0f])
    }
}

fun sha1(str: String): String = MessageDigest.getInstance("SHA-1").digest(str.toByteArray()).toHex()

fun parseCookieString(cookie: String): Map<String, String> = buildMap {
    cookie.split(';').forEach { part ->
        val separator = part.indexOf('=')
        if (separator > 0) {
            val key = part.substring(0, separator).trim()
            if (key.isNotEmpty()) put(key, part.substring(separator + 1).trim())
        }
    }
}

fun String.parseTime(): Int? {
    val fields = split(':')
    if (fields.size !in 2..3) return null
    val values = fields.map(String::toIntOrNull)
    if (values.any { it == null || it < 0 }) return null
    val seconds = values.filterNotNull()
    return when (seconds.size) {
        2 -> seconds[0] * 60 + seconds[1]
        3 -> seconds[0] * 3600 + seconds[1] * 60 + seconds[2]
        else -> null
    }
}

fun isPrivateId(browseId: String): Boolean = browseId.contains("privately", ignoreCase = true)
