/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
internal data class CanvasCacheEntry(
    val mediaId: String,
    val artwork: CanvasArtwork,
    val regularFileName: String? = null,
    val verticalFileName: String? = null,
    val createdAtMs: Long,
    val lastAccessedAtMs: Long,
) {
    fun byteSize(directory: File): Long =
        listOfNotNull(regularFileName, verticalFileName)
            .distinct()
            .sumOf { name -> directory.resolve(name).takeIf(File::isUsableFile)?.length() ?: 0L }

    fun toPlayableArtwork(directory: File, preferCachedOnly: Boolean): CanvasArtwork? {
        val normal = regularFileName?.let(directory::resolve)?.validVideoUri()
        val tall = verticalFileName?.let(directory::resolve)?.validVideoUri()
        if (normal == null && tall == null) return null

        return artwork.copy(
            static = artwork.static.takeUnless { preferCachedOnly },
            animated = if (preferCachedOnly) normal else artwork.animated?.takeIf { it.isNotBlank() } ?: normal,
            videoUrl = normal,
            animatedVertical = if (preferCachedOnly) tall else artwork.animatedVertical?.takeIf { it.isNotBlank() } ?: tall,
            videoUrlVertical = tall,
        )
    }

    private fun File.validVideoUri(): String? = takeIf { it.isUsableFile() && it.isValidCanvasVideo() }
        ?.let { Uri.fromFile(it).toString() }
}

internal enum class CanvasVideoVariant(val filePrefix: String) {
    Regular("regular"),
    Vertical("vertical"),
}

internal object CanvasPlaybackCachePersistence {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    fun restore(file: File): List<CanvasCacheEntry> {
        val content = file.readText()
        if (content.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(CanvasCacheEntry.serializer()), content)
        }.getOrElse {
            val previousFormat = json.decodeFromString(
                MapSerializer(String.serializer(), CanvasArtwork.serializer()),
                content,
            )
            val timestamp = System.currentTimeMillis()
            previousFormat.map { (id, artwork) ->
                CanvasCacheEntry(
                    mediaId = id,
                    artwork = artwork,
                    createdAtMs = timestamp,
                    lastAccessedAtMs = timestamp,
                )
            }
        }
    }

    fun persist(file: File, entries: Collection<CanvasCacheEntry>): Boolean = try {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(ListSerializer(CanvasCacheEntry.serializer()), entries.toList()))
        true
    } catch (failure: Exception) {
        CanvasLog.e(failure, "Failed to persist canvas cache to disk")
        false
    }
}

internal fun File.isUsableFile(): Boolean = isFile && length() > 0L

internal fun File.isValidCanvasVideo(): Boolean {
    val extractor = MediaExtractor()
    val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS)
    return try {
        extractor.setDataSource(absolutePath)
        (0 until extractor.trackCount).any { index ->
            val format = extractor.getTrackFormat(index)
            format.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/") &&
                decoders.findDecoderForFormat(format) != null
        }
    } catch (failure: Throwable) {
        CanvasLog.tag("CanvasCache").w(failure, "Failed to inspect cached canvas video")
        false
    } finally {
        extractor.release()
    }
}

