package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator

internal enum class ResponsiveItemLayout {
    SEARCH,
    SUMMARY,
    SUGGESTION,
}

internal object ResponsiveItemParser {
    fun parse(renderer: MusicResponsiveListItemRenderer, layout: ResponsiveItemLayout): YTItem? {
        val columns = renderer.flexColumns
        val secondary = columns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.splitBySeparator()
        if (layout != ResponsiveItemLayout.SUGGESTION && secondary == null) return null
        return when {
            renderer.isArtist -> parseArtist(renderer, layout)
            renderer.isAlbum -> parseAlbum(renderer, layout, secondary)
            renderer.isPlaylist -> parsePlaylist(renderer, layout, secondary)
            else -> null
        }
    }

    private fun parseArtist(
        renderer: MusicResponsiveListItemRenderer,
        layout: ResponsiveItemLayout,
    ): ArtistItem? {
        val endpoint = renderer.navigationEndpoint?.browseEndpoint ?: return null
        val title = renderer.flexColumns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.firstOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val actions = renderer.menu?.menuRenderer?.items.orEmpty()
        val shuffle = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint
        val radio = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint
        if (layout != ResponsiveItemLayout.SUGGESTION && (shuffle == null || radio == null)) return null

        return ArtistItem(
            id = endpoint.browseId,
            title = title,
            thumbnail = thumbnail,
            shuffleEndpoint = shuffle,
            radioEndpoint = radio,
        )
    }

    private fun parseAlbum(
        renderer: MusicResponsiveListItemRenderer,
        layout: ResponsiveItemLayout,
        secondary: List<List<com.frikimusic.ytengine.innertube.models.Run>>?,
    ): AlbumItem? {
        val browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null
        val title = renderer.flexColumns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.firstOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val playButton = renderer.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer
        val playlistId = when (layout) {
            ResponsiveItemLayout.SEARCH -> playButton?.playNavigationEndpoint?.anyWatchEndpoint?.playlistId
            ResponsiveItemLayout.SUMMARY -> playButton?.playNavigationEndpoint?.watchPlaylistEndpoint?.playlistId
            ResponsiveItemLayout.SUGGESTION -> renderer.menu?.menuRenderer?.items
                ?.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint?.playlistId
        } ?: return null
        val artistGroup = secondary?.getOrNull(1)
        val artists = artistGroup?.oddElements()?.map { run ->
            Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
        } ?: return null
        val yearGroup = if (layout == ResponsiveItemLayout.SUGGESTION) {
            secondary?.lastOrNull()
        } else {
            secondary?.getOrNull(2)
        }
        val year = yearGroup?.firstOrNull()?.text?.toIntOrNull()
        val explicit = renderer.badges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }

        return AlbumItem(
            browseId = browseId,
            playlistId = playlistId,
            title = title,
            artists = artists,
            year = year,
            thumbnail = thumbnail,
            explicit = explicit,
        )
    }

    private fun parsePlaylist(
        renderer: MusicResponsiveListItemRenderer,
        layout: ResponsiveItemLayout,
        secondary: List<List<com.frikimusic.ytengine.innertube.models.Run>>?,
    ): PlaylistItem? {
        if (layout == ResponsiveItemLayout.SUGGESTION) return null
        val browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null
        val title = renderer.flexColumns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.firstOrNull()?.text ?: return null
        val authorRun = secondary?.getOrNull(if (layout == ResponsiveItemLayout.SUMMARY) 1 else 0)
            ?.firstOrNull() ?: return null
        val author = Artist(
            name = authorRun.text,
            id = authorRun.navigationEndpoint?.browseEndpoint?.browseId,
        )
        val columns = renderer.flexColumns
        val songCount = columns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.lastOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val button = renderer.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer
        val play = button?.playNavigationEndpoint?.watchPlaylistEndpoint ?: return null
        val actions = renderer.menu?.menuRenderer?.items.orEmpty()
        val shuffle = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint ?: return null
        val radio = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint ?: return null

        return PlaylistItem(
            id = browseId.removePrefix("VL"),
            title = title,
            author = author,
            songCountText = songCount,
            thumbnail = thumbnail,
            playEndpoint = play,
            shuffleEndpoint = shuffle,
            radioEndpoint = radio,
        )
    }
}
