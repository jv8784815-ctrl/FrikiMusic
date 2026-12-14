/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import com.frikimusic.data.model.Album
import com.frikimusic.data.model.AlbumSource
import com.frikimusic.data.model.Playlist
import com.frikimusic.data.model.PlaylistSource
import com.frikimusic.data.model.Song

sealed interface HomeSectionItem {
    val itemId: String
    val title: String
    val subtitle: String
    val thumbnailUrl: String
    val isExplicit: Boolean
    val isVideo: Boolean

    data class SongEntry(
        val song: Song,
        override val isExplicit: Boolean = false,
        override val isVideo: Boolean = false,
    ) : HomeSectionItem {
        override val itemId: String get() = song.id
        override val title: String get() = song.title
        override val subtitle: String get() = song.artist
        override val thumbnailUrl: String get() = song.thumbnailUrl
    }

    data class AlbumEntry(
        val album: Album,
        override val isExplicit: Boolean = false,
    ) : HomeSectionItem {
        override val itemId: String get() = album.id
        override val title: String get() = album.title
        override val subtitle: String get() = album.artist
        override val thumbnailUrl: String get() = album.thumbnailUrl
        override val isVideo: Boolean get() = false
    }

    data class PlaylistEntry(
        val playlist: Playlist,
        val subtitleOverride: String = "Playlist",
    ) : HomeSectionItem {
        override val itemId: String get() = playlist.id
        override val title: String get() = playlist.title
        override val subtitle: String get() = subtitleOverride
        override val thumbnailUrl: String get() = playlist.thumbnailUrl
        override val isExplicit: Boolean get() = false
        override val isVideo: Boolean get() = false
    }

    data class ArtistEntry(
        val name: String,
        val artistThumbnailUrl: String,
    ) : HomeSectionItem {
        override val itemId: String get() = name
        override val title: String get() = name
        override val subtitle: String get() = "Artista"
        override val thumbnailUrl: String get() = artistThumbnailUrl
        override val isExplicit: Boolean get() = false
        override val isVideo: Boolean get() = false
    }
}

data class HomeSection(
    val title: String,
    val items: List<HomeSectionItem>,
    val moreBrowseId: String? = null,
) {
    val songs: List<Song> get() = items.filterIsInstance<HomeSectionItem.SongEntry>().map { it.song }
}

fun HomeSectionItem.AlbumEntry.toAlbum(): Album = album.copy(source = AlbumSource.YOUTUBE)

fun HomeSectionItem.PlaylistEntry.toPlaylist(): Playlist = playlist.copy(source = PlaylistSource.YOUTUBE)

internal data class CachedHomeSection(
    val title: String,
    val moreBrowseId: String?,
    val items: List<CachedHomeItem>,
)

internal data class CachedHomeItem(
    val type: String,
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val isExplicit: Boolean,
    val isVideo: Boolean,
    val year: Int? = null,
)

internal fun HomeSectionItem.toCachedItem(): CachedHomeItem = when (this) {
    is HomeSectionItem.SongEntry -> CachedHomeItem("song", song.videoId, title, subtitle, thumbnailUrl, isExplicit, isVideo)
    is HomeSectionItem.AlbumEntry -> CachedHomeItem("album", album.id, title, subtitle, thumbnailUrl, isExplicit, false, album.year)
    is HomeSectionItem.PlaylistEntry -> CachedHomeItem("playlist", playlist.id, title, subtitle, thumbnailUrl, false, false)
    is HomeSectionItem.ArtistEntry -> CachedHomeItem("artist", name, title, subtitle, thumbnailUrl, false, false)
}

internal fun CachedHomeItem.toHomeSectionItem(): HomeSectionItem? = when (type) {
    "song" -> HomeSectionItem.SongEntry(Song(id, title, subtitle, 0, thumbnailUrl, id), isExplicit, isVideo)
    "album" -> HomeSectionItem.AlbumEntry(Album(id, title, subtitle, year, thumbnailUrl), isExplicit)
    "playlist" -> HomeSectionItem.PlaylistEntry(Playlist(id, title, thumbnailUrl, 0))
    "artist" -> HomeSectionItem.ArtistEntry(title, thumbnailUrl)
    else -> null
}
