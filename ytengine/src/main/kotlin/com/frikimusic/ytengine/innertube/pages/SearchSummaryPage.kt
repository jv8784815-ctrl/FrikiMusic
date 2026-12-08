package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.MusicCardShelfRenderer
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.filterExplicit
import com.frikimusic.ytengine.innertube.models.filterVideoSongs
import com.frikimusic.ytengine.innertube.models.filterYoutubeShorts
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

data class SearchSummary(
  val title: String,
  val items: List<YTItem>,
)

data class SearchSummaryPage(
  val summaries: List<SearchSummary>,
) {
  fun filterExplicit(enabled: Boolean) =
    if (enabled) {
      SearchSummaryPage(
        GroupedItemFilter.apply(
          groups = summaries,
          entries = SearchSummary::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterExplicit() },
        ),
      )
    } else {
      this
    }

  fun filterVideoSongs(disableVideos: Boolean) =
    if (disableVideos) {
      SearchSummaryPage(
        GroupedItemFilter.apply(
          groups = summaries,
          entries = SearchSummary::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterVideoSongs(true) },
          preserve = { it.title == "Videos" },
        )
      )
    } else {
      this
    }

  fun filterYoutubeShorts(enabled: Boolean = false) =
    if (enabled) {
      SearchSummaryPage(
        GroupedItemFilter.apply(
          groups = summaries,
          entries = SearchSummary::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterYoutubeShorts(true) },
        ),
      )
    } else {
      this
    }

  companion object {
    fun fromMusicCardShelfRenderer(renderer: MusicCardShelfRenderer): YTItem? {
      val subtitle = renderer.subtitle.runs?.splitBySeparator()
      return when {
        renderer.onTap.watchEndpoint != null -> {
          SongItem(
            id = renderer.onTap.watchEndpoint.videoId ?: return null,
            title = renderer.title.runs?.firstOrNull()?.text ?: return null,
            artists =
              subtitle?.getOrNull(1)?.oddElements()?.map {
                Artist(
                  name = it.text,
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              } ?: return null,
            album =
              subtitle
                .getOrNull(2)
                ?.firstOrNull()
                ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
                ?.let {
                  Album(
                    name = it.text,
                    id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                  )
                },
            duration = subtitle.lastOrNull()?.firstOrNull()?.text?.parseTime(),
            musicVideoType = renderer.onTap.musicVideoType,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            explicit =
              renderer.subtitleBadges?.find {
                it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
              } != null,
          )
        }
        renderer.onTap.browseEndpoint?.isArtistEndpoint == true -> {
          ArtistItem(
            id = renderer.onTap.browseEndpoint.browseId,
            title = renderer.title.runs?.firstOrNull()?.text ?: return null,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            shuffleEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint ?: return null,
            radioEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MIX" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint ?: return null,
          )
        }
        renderer.onTap.browseEndpoint?.isAlbumEndpoint == true -> {
          AlbumItem(
            browseId = renderer.onTap.browseEndpoint.browseId,
            playlistId =
              renderer.buttons.firstOrNull()?.buttonRenderer?.command?.anyWatchEndpoint?.playlistId
                ?: return null,
            title = renderer.title.runs?.firstOrNull()?.text ?: return null,
            artists =
              subtitle?.getOrNull(1)?.oddElements()?.map {
                Artist(
                  name = it.text,
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              } ?: return null,
            year = null,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            explicit =
              renderer.subtitleBadges?.find {
                it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
              } != null,
          )
        }
        renderer.onTap.browseEndpoint?.isPlaylistEndpoint == true -> {
          PlaylistItem(
            id = renderer.onTap.browseEndpoint.browseId.removePrefix("VL"),
            title =
              renderer.header?.musicCardShelfHeaderBasicRenderer?.title?.runs?.joinToString(
                separator = ""
              ) {
                it.text
              } ?: return null,
            author =
              Artist(
                id = null,
                name = renderer.subtitle.runs?.joinToString { it.text } ?: return null,
              ),
            songCountText = null,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            playEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "PLAY_ARROW" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint ?: return null,
            shuffleEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint ?: return null,
            radioEndpoint = null,
          )
        }
        else -> null
      }
    }

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
      if (renderer.flexColumns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.splitBySeparator() == null) return null
      return if (renderer.isSong) {
        ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.SEARCH_SUMMARY)
      } else {
        ResponsiveItemParser.parse(renderer, ResponsiveItemLayout.SUMMARY)
      }
    }
  }
}
