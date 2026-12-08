package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator

internal enum class TwoRowAlbumLayout {
    HOME,
    LIBRARY,
    RELEASES,
    ARTIST_ITEMS,
    ARTIST_PAGE,
    RELATED,
    CHART,
}

internal object TwoRowAlbumParser {
    fun parse(renderer: MusicTwoRowItemRenderer, layout: TwoRowAlbumLayout): AlbumItem? {
        val browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null
        val playEndpoint = renderer.thumbnailOverlay?.musicItemThumbnailOverlayRenderer?.content
            ?.musicPlayButtonRenderer?.playNavigationEndpoint
        val playlistId = when (layout) {
            TwoRowAlbumLayout.ARTIST_ITEMS, TwoRowAlbumLayout.ARTIST_PAGE ->
                playEndpoint?.anyWatchEndpoint?.playlistId
            else -> playEndpoint?.watchPlaylistEndpoint?.playlistId
        } ?: return null
        val title = renderer.title.runs?.firstOrNull()?.text ?: return null
        val subtitleRuns = renderer.subtitle?.runs
        val artists = when (layout) {
            TwoRowAlbumLayout.HOME -> subtitleRuns?.oddElements()?.drop(1)?.map { run ->
                Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
            }
            TwoRowAlbumLayout.LIBRARY -> subtitleRuns.orEmpty().mapNotNull { run ->
                run.navigationEndpoint?.browseEndpoint?.browseId?.let { browseId ->
                    Artist(id = browseId, name = run.text)
                }
            }
            TwoRowAlbumLayout.RELEASES -> {
                val parsedArtists = subtitleRuns?.splitBySeparator()?.getOrNull(1)?.oddElements()
                    ?.map { run ->
                    Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                    } ?: return null
                parsedArtists
            }
            TwoRowAlbumLayout.RELATED -> subtitleRuns?.splitBySeparator()?.getOrNull(1)
                ?.oddElements()?.map { run ->
                    Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }
            TwoRowAlbumLayout.CHART -> subtitleRuns?.oddElements()?.drop(1)?.mapNotNull { run ->
                run.navigationEndpoint?.browseEndpoint?.browseId?.let { browseId ->
                    Artist(name = run.text, id = browseId)
                }
            }
            else -> null
        }
        val thumbnail = renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val explicit = renderer.subtitleBadges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }

        return AlbumItem(
            browseId = browseId,
            playlistId = playlistId,
            title = title,
            artists = artists,
            year = if (layout == TwoRowAlbumLayout.HOME) null else subtitleRuns?.lastOrNull()?.text?.toIntOrNull(),
            thumbnail = thumbnail,
            explicit = explicit,
        )
    }
}
