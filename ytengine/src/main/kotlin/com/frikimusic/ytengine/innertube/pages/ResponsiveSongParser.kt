package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.clean
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

internal enum class ResponsiveSongLayout(
    val albumColumn: Int?,
    val artistsRequired: Boolean,
    val durationFromFixedColumn: Boolean,
    val includeEndpoint: Boolean,
    val includeSetVideoId: Boolean = false,
    val includeHistoryToken: Boolean = false,
    val rawArtistRuns: Boolean = false,
    val emptyArtistIds: Boolean = false,
    val allowEmptyAlbumId: Boolean = false,
    val requireAlbumBrowseId: Boolean = false,
) {
    ARTIST_ITEMS(-1, true, true, true),
    PLAYLIST(2, false, true, true, includeSetVideoId = true),
    RELATED(2, true, false, false),
    HISTORY(3, false, true, true, includeHistoryToken = true),
    ARTIST_PAGE(-1, true, false, true),
    LIBRARY(2, false, true, true, rawArtistRuns = true, emptyArtistIds = true, allowEmptyAlbumId = true),
    SEARCH(-2, true, false, false),
    SEARCH_SUMMARY(-3, true, false, false),
    SUGGESTION(2, true, false, false, requireAlbumBrowseId = true),
    CHART(-4, false, false, false)
}

internal object ResponsiveSongParser {
    fun parse(
        renderer: MusicResponsiveListItemRenderer,
        layout: ResponsiveSongLayout,
    ): SongItem? {
        if (layout == ResponsiveSongLayout.CHART) return parseChart(renderer)
        val columns = renderer.flexColumns
        val metadataRuns = columns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
        val groupedMetadata = metadataRuns?.splitBySeparator()
        if ((layout == ResponsiveSongLayout.SEARCH || layout == ResponsiveSongLayout.SEARCH_SUMMARY) && groupedMetadata == null) return null
        val summaryMetadata = if (layout == ResponsiveSongLayout.SEARCH_SUMMARY) {
            val secondary = groupedMetadata ?: return null
            val third = columns.getOrNull(2)?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
                ?.splitBySeparator().orEmpty()
            (secondary + third).clean()
        } else {
            null
        }

        val videoId = renderer.playlistItemData?.videoId
            ?: renderer.navigationEndpoint?.watchEndpoint?.videoId
            ?: renderer.overlay?.musicItemThumbnailOverlayRenderer?.content
                ?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint?.videoId
            ?: columns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer?.text?.runs
                ?.firstOrNull()?.navigationEndpoint?.watchEndpoint?.videoId
            ?: return null

        val title = columns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer
            ?.text?.runs?.firstOrNull()?.text ?: return null
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val rowArtists = if (layout.rawArtistRuns) {
            metadataRuns?.oddElements()
        } else if (layout == ResponsiveSongLayout.SEARCH_SUMMARY) {
            summaryMetadata?.getOrNull(0)?.oddElements()
        } else {
            groupedMetadata?.firstOrNull()?.oddElements()
        }
        val artists = rowArtists?.map { run ->
            val artistId = run.navigationEndpoint?.browseEndpoint?.browseId
            Artist(name = run.text, id = if (layout.emptyArtistIds) artistId.orEmpty() else artistId)
        }
        if (artists == null && layout.artistsRequired) return null

        val albumRun = when (layout.albumColumn) {
            -1 -> columns.lastOrNull()?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.firstOrNull()
            -2 -> groupedMetadata?.getOrNull(1)?.firstOrNull()
                ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
            -3 -> summaryMetadata?.getOrNull(1)?.firstOrNull()
                ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
            null -> null
            else -> columns.getOrNull(layout.albumColumn)?.musicResponsiveListItemFlexColumnRenderer
                ?.text?.runs?.firstOrNull()
        }
        val albumBrowseId = albumRun?.navigationEndpoint?.browseEndpoint?.browseId
        if (layout.requireAlbumBrowseId && albumRun != null && albumBrowseId == null) return null
        val album = albumRun?.let { run ->
            when {
                albumBrowseId != null -> Album(run.text, albumBrowseId)
                layout.allowEmptyAlbumId -> Album(run.text, "")
                else -> null
            }
        }

        val durationText = if (layout == ResponsiveSongLayout.SEARCH || layout == ResponsiveSongLayout.SEARCH_SUMMARY) {
            groupedMetadata?.lastOrNull()?.firstOrNull()?.text
        } else if (layout.durationFromFixedColumn) {
            renderer.fixedColumns?.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer
                ?.text?.runs?.firstOrNull()?.text
        } else {
            null
        }
        val libraryTokens = PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
        val overlayEndpoint = renderer.overlay?.musicItemThumbnailOverlayRenderer?.content
            ?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint

        return SongItem(
            id = videoId,
            title = title,
            artists = artists.orEmpty(),
            album = album,
            duration = durationText?.parseTime(),
            musicVideoType = renderer.musicVideoType,
            thumbnail = thumbnail,
            explicit = renderer.badges.orEmpty().any { badge ->
                badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
            },
            endpoint = overlayEndpoint.takeIf { layout.includeEndpoint },
            setVideoId = if (layout.includeSetVideoId) {
                renderer.playlistItemData?.playlistSetVideoId
                    ?: renderer.navigationEndpoint?.watchEndpoint?.playlistSetVideoId
                    ?: overlayEndpoint?.playlistSetVideoId
                    ?: columns.firstOrNull()?.musicResponsiveListItemFlexColumnRenderer?.text
                        ?.runs?.firstOrNull()?.navigationEndpoint?.watchEndpoint?.playlistSetVideoId
            } else {
                null
            },
            libraryAddToken = libraryTokens.addToken,
            libraryRemoveToken = libraryTokens.removeToken,
            historyRemoveToken = if (layout.includeHistoryToken) {
                renderer.menu?.menuRenderer?.items
                    ?.firstOrNull { it.menuServiceItemRenderer?.icon?.iconType == "REMOVE_FROM_HISTORY" }
                    ?.menuServiceItemRenderer?.serviceEndpoint?.feedbackEndpoint?.feedbackToken
            } else {
                null
            },
        )
    }

    private fun parseChart(renderer: MusicResponsiveListItemRenderer): SongItem? {
        val columns = renderer.flexColumns
        if (columns.size < 3) return null
        val videoId = renderer.playlistItemData?.videoId ?: return null
        val firstColumn = columns.getOrNull(0)?.musicResponsiveListItemFlexColumnRenderer?.text
            ?: return null
        val secondColumn = columns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer?.text
            ?: return null
        val title = firstColumn.runs?.firstOrNull()?.text?.takeIf { it.isNotBlank() } ?: return null
        val artists = secondColumn.runs?.mapNotNull { run ->
            run.text.takeIf(String::isNotBlank)?.let { name ->
                Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
            }
        } ?: emptyList()
        val thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
        val chartMetadata = columns.getOrNull(2)?.musicResponsiveListItemFlexColumnRenderer?.text
        val explicit = renderer.badges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }

        return SongItem(
            id = videoId,
            title = title,
            artists = artists,
            thumbnail = thumbnail,
            musicVideoType = renderer.musicVideoType,
            explicit = explicit,
            chartPosition = chartMetadata?.runs?.firstOrNull()?.text?.toIntOrNull(),
            chartChange = chartMetadata?.runs?.getOrNull(1)?.text,
        )
    }
}
