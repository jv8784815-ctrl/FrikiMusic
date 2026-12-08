package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.utils.parseTime

internal object AlbumTrackParser {
    fun parse(renderer: MusicResponsiveListItemRenderer, album: AlbumItem?): SongItem? {
        val columns = renderer.flexColumns
        val videoId = renderer.playlistItemData?.videoId
            ?: renderer.navigationEndpoint?.watchEndpoint?.videoId
            ?: renderer.overlay?.musicItemThumbnailOverlayRenderer?.content
                ?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint?.videoId
            ?: columns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
                ?.firstOrNull()?.navigationEndpoint?.watchEndpoint?.videoId
            ?: return null
        val title = PageHelper.extractRuns(columns, "MUSIC_VIDEO").firstOrNull()?.text ?: return null
        val duration = renderer.fixedColumns?.firstOrNull()
            ?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.firstOrNull()?.text?.parseTime()
            ?: return null
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
            ?: album?.thumbnail
            ?: return null
        val listedArtists = PageHelper.extractRuns(columns, "MUSIC_PAGE_TYPE_ARTIST").map { run ->
            Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
        }
        val albumRun = columns.getOrNull(2)?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.firstOrNull()
        val resolvedAlbum = album?.let { Album(it.title, it.browseId) }
            ?: albumRun?.let { run ->
                Album(run.text, run.navigationEndpoint?.browseEndpoint?.browseId ?: return null)
            }
            ?: return null
        val libraryTokens = PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
        val explicit = renderer.badges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }

        return SongItem(
            id = videoId,
            title = title,
            artists = listedArtists.ifEmpty { album?.artists.orEmpty() },
            album = resolvedAlbum,
            duration = duration,
            musicVideoType = renderer.musicVideoType,
            thumbnail = thumbnail,
            explicit = explicit,
            libraryAddToken = libraryTokens.addToken,
            libraryRemoveToken = libraryTokens.removeToken,
        )
    }
}
