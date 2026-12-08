package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.PlaylistPanelVideoRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

internal object PlaylistPanelSongParser {
    fun parse(renderer: PlaylistPanelVideoRenderer): SongItem? {
        val lines = renderer.longBylineText?.runs?.splitBySeparator() ?: return null
        val videoId = renderer.videoId ?: return null
        val title = renderer.title?.runs?.firstOrNull()?.text ?: return null
        val duration = renderer.lengthText?.runs?.firstOrNull()?.text?.parseTime() ?: return null
        val artwork = renderer.thumbnail.thumbnails.lastOrNull()?.url ?: return null
        val artists = lines.firstOrNull()?.oddElements()?.map { run ->
            Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
        } ?: return null
        val album = lines.getOrNull(1)?.firstOrNull()?.let { run ->
            run.navigationEndpoint?.browseEndpoint?.browseId?.let { browseId ->
                Album(name = run.text, id = browseId)
            }
        }
        val libraryTokens = PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
        val explicit = renderer.badges.orEmpty().any { badge ->
            badge.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        }

        return SongItem(
            id = videoId,
            title = title,
            artists = artists,
            album = album,
            duration = duration,
            musicVideoType = renderer.navigationEndpoint.musicVideoType,
            thumbnail = artwork,
            explicit = explicit,
            libraryAddToken = libraryTokens.addToken,
            libraryRemoveToken = libraryTokens.removeToken,
        )
    }
}
