package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.YTItem

data class LibraryPage(
  val items: List<YTItem>,
  val continuation: String?,
) {
  companion object {
    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      TwoRowItemParser.parse(renderer, TwoRowItemLayout.LIBRARY)

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
      return when {
        renderer.isSong -> ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.LIBRARY)
        renderer.isArtist ->
          ArtistItem(
            id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
            title =
              renderer.flexColumns
                .firstOrNull()
                ?.musicResponsiveListItemFlexColumnRenderer
                ?.text
                ?.runs
                ?.firstOrNull()
                ?.text ?: return null,
            thumbnail =
              renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            shuffleEndpoint =
              renderer.menu
                ?.menuRenderer
                ?.items
                ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.menuNavigationItemRenderer
                ?.navigationEndpoint
                ?.watchPlaylistEndpoint,
            radioEndpoint =
              renderer.menu
                ?.menuRenderer
                ?.items
                ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
                ?.menuNavigationItemRenderer
                ?.navigationEndpoint
                ?.watchPlaylistEndpoint
          )
        else -> {
          println(
            "[UPLOAD_DEBUG] LibraryPage.parse: Not a song or artist, isSong=${renderer.isSong}, isArtist=${renderer.isArtist}"
          )
          null
        }
      }
    }
  }
}
