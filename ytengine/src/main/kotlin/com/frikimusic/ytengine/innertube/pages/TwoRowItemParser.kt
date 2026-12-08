package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator

internal enum class TwoRowItemLayout {
    HOME,
    LIBRARY,
    ARTIST_ITEMS,
    ARTIST_PAGE,
    RELATED,
    CHART,
}

internal object TwoRowItemParser {
    fun parse(renderer: MusicTwoRowItemRenderer, layout: TwoRowItemLayout): YTItem? = when {
        renderer.isAlbum -> TwoRowAlbumParser.parse(renderer, layout.albumLayout())
        renderer.isSong -> parseSong(renderer, layout)
        renderer.isPlaylist -> parsePlaylist(renderer, layout)
        renderer.isArtist -> parseArtist(renderer, layout)
        else -> null
    }

    private fun TwoRowItemLayout.albumLayout() = when (this) {
        TwoRowItemLayout.HOME -> TwoRowAlbumLayout.HOME
        TwoRowItemLayout.LIBRARY -> TwoRowAlbumLayout.LIBRARY
        TwoRowItemLayout.ARTIST_ITEMS -> TwoRowAlbumLayout.ARTIST_ITEMS
        TwoRowItemLayout.ARTIST_PAGE -> TwoRowAlbumLayout.ARTIST_PAGE
        TwoRowItemLayout.RELATED -> TwoRowAlbumLayout.RELATED
        TwoRowItemLayout.CHART -> TwoRowAlbumLayout.CHART
    }

    private fun parseSong(renderer: MusicTwoRowItemRenderer, layout: TwoRowItemLayout): SongItem? {
        val watch = renderer.navigationEndpoint.watchEndpoint ?: return null
        val title = renderer.title.runs?.firstOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val explicit = renderer.subtitleBadges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }
        val subtitle = renderer.subtitle?.runs
        val artists = when (layout) {
            TwoRowItemLayout.HOME -> {
                val runs = subtitle?.oddElements() ?: return null
                val listed = runs.filter { run ->
                    val browseId = run.navigationEndpoint?.browseEndpoint?.browseId
                    browseId?.startsWith("UC") == true ||
                        (browseId != null && !browseId.startsWith("MPREb_"))
                }.map { run ->
                    Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }
                listed.ifEmpty {
                    runs.firstOrNull()?.let { listOf(Artist(name = it.text, id = null)) }.orEmpty()
                }
            }
            TwoRowItemLayout.ARTIST_ITEMS -> subtitle?.splitBySeparator()?.firstOrNull()
                ?.oddElements()?.map { run ->
                    Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                } ?: return null
            TwoRowItemLayout.ARTIST_PAGE -> {
                val runs = subtitle?.oddElements() ?: return null
                runs.filter { run ->
                    run.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("UC") == true ||
                        run.navigationEndpoint?.browseEndpoint != null
                }.map { run ->
                    Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }.ifEmpty {
                    runs.firstOrNull()?.let { listOf(Artist(name = it.text, id = null)) }.orEmpty()
                }
            }
            TwoRowItemLayout.CHART -> subtitle?.mapNotNull { run ->
                run.navigationEndpoint?.browseEndpoint?.browseId?.let { browseId ->
                    Artist(name = run.text, id = browseId)
                }
            } ?: return null
            TwoRowItemLayout.LIBRARY, TwoRowItemLayout.RELATED -> return null
        }
        val album = if (layout == TwoRowItemLayout.HOME) {
            subtitle?.firstOrNull { run ->
                run.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPREb_") == true
            }?.let { run ->
                Album(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId ?: return@let null)
            }
        } else {
            null
        }
        val id = watch.videoId ?: return null

        return SongItem(
            id = id,
            title = title,
            artists = artists,
            album = album,
            musicVideoType = renderer.musicVideoType,
            thumbnail = thumbnail,
            explicit = explicit,
            endpoint = watch.takeIf { layout == TwoRowItemLayout.ARTIST_ITEMS },
        )
    }

    private fun parsePlaylist(renderer: MusicTwoRowItemRenderer, layout: TwoRowItemLayout): PlaylistItem? {
        if (layout == TwoRowItemLayout.CHART) return null
        val browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null
        val title = renderer.title.runs?.firstOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val subtitle = renderer.subtitle?.runs
        val actions = renderer.menu?.menuRenderer?.items.orEmpty()
        val play = renderer.thumbnailOverlay?.musicItemThumbnailOverlayRenderer?.content
            ?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchPlaylistEndpoint
        val shuffle = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint
        val radio = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint
        val requiresActions = layout != TwoRowItemLayout.LIBRARY
        if (requiresActions && (play == null || shuffle == null)) return null
        if (layout in setOf(TwoRowItemLayout.ARTIST_ITEMS, TwoRowItemLayout.ARTIST_PAGE) && radio == null) return null
        val author = when (layout) {
            TwoRowItemLayout.HOME, TwoRowItemLayout.ARTIST_PAGE -> subtitle?.firstOrNull()?.let { Artist(name = it.text, id = null) }
                ?: return null
            TwoRowItemLayout.LIBRARY -> subtitle?.firstOrNull()?.let { run ->
                Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
            }
            TwoRowItemLayout.ARTIST_ITEMS -> subtitle?.firstOrNull()?.let { run ->
                Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
            }
            TwoRowItemLayout.RELATED -> subtitle?.lastOrNull()?.let { Artist(name = it.text, id = null) }
                ?: return null
            TwoRowItemLayout.CHART -> return null
        }
        val count = when (layout) {
            TwoRowItemLayout.HOME, TwoRowItemLayout.ARTIST_PAGE -> null
            TwoRowItemLayout.LIBRARY -> subtitle?.lastOrNull()?.text
            TwoRowItemLayout.ARTIST_ITEMS -> subtitle?.getOrNull(4)?.text
            TwoRowItemLayout.RELATED -> subtitle?.findLast { run ->
                run.text.any { it.isDigit() } && !run.text.contains("view", ignoreCase = true)
            }?.text
            TwoRowItemLayout.CHART -> return null
        }

        return PlaylistItem(
            id = browseId.removePrefix("VL"),
            title = title,
            author = author,
            songCountText = count,
            thumbnail = thumbnail,
            playEndpoint = play,
            shuffleEndpoint = shuffle,
            radioEndpoint = radio,
            isEditable = layout == TwoRowItemLayout.LIBRARY && actions.any {
                it.menuNavigationItemRenderer?.icon?.iconType == "EDIT"
            },
        )
    }

    private fun parseArtist(renderer: MusicTwoRowItemRenderer, layout: TwoRowItemLayout): ArtistItem? {
        if (layout == TwoRowItemLayout.CHART) return null
        if (layout == TwoRowItemLayout.ARTIST_ITEMS) return null
        val browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null
        val title = when (layout) {
            TwoRowItemLayout.HOME, TwoRowItemLayout.LIBRARY, TwoRowItemLayout.ARTIST_PAGE -> renderer.title.runs?.lastOrNull()?.text
            TwoRowItemLayout.RELATED -> renderer.title.runs?.firstOrNull()?.text
            TwoRowItemLayout.ARTIST_ITEMS -> null
            TwoRowItemLayout.CHART -> null
        } ?: return null
        val thumbnail = renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val actions = renderer.menu?.menuRenderer?.items.orEmpty()
        val shuffle = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint ?: return null
        val radio = actions.firstOrNull { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
            ?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint ?: return null
        val channelId = if (layout == TwoRowItemLayout.ARTIST_PAGE) {
            actions.firstOrNull { it.toggleMenuServiceItemRenderer?.defaultIcon?.iconType == "SUBSCRIBE" }
                ?.toggleMenuServiceItemRenderer?.defaultServiceEndpoint?.subscribeEndpoint?.channelIds?.firstOrNull()
        } else {
            null
        }

        return ArtistItem(
            id = browseId,
            title = title,
            thumbnail = thumbnail,
            channelId = channelId,
            shuffleEndpoint = shuffle,
            radioEndpoint = radio,
        )
    }
}
