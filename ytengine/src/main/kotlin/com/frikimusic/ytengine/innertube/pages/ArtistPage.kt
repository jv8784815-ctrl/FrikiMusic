package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.BrowseEndpoint
import com.frikimusic.ytengine.innertube.models.MusicCarouselShelfRenderer
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.MusicShelfRenderer
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.Run
import com.frikimusic.ytengine.innertube.models.SectionListRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.getItems
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator

data class ArtistSection(
  val title: String,
  val items: List<YTItem>,
  val moreEndpoint: BrowseEndpoint?,
)

data class ArtistPage(
  val artist: ArtistItem,
  val sections: List<ArtistSection>,
  val description: String?,
  val subscriberCountText: String?,
  val monthlyListenerCount: String? = null,
  val descriptionRuns: List<Run>? = null,
) {
  companion object {
    fun fromSectionListRendererContent(content: SectionListRenderer.Content): ArtistSection? {
      return when {
        content.musicShelfRenderer != null -> fromMusicShelfRenderer(content.musicShelfRenderer)
        content.musicCarouselShelfRenderer != null ->
          fromMusicCarouselShelfRenderer(content.musicCarouselShelfRenderer)
        else -> null
      }
    }

    private fun fromMusicShelfRenderer(renderer: MusicShelfRenderer): ArtistSection? {
      return ArtistSection(
        title = renderer.title?.runs?.firstOrNull()?.text ?: "",
        items =
          renderer.contents
            ?.getItems()
            ?.mapNotNull { fromMusicResponsiveListItemRenderer(it) }
            ?.ifEmpty { null } ?: return null,
        moreEndpoint = renderer.title?.runs?.firstOrNull()?.navigationEndpoint?.browseEndpoint
      )
    }

    private fun fromMusicCarouselShelfRenderer(
      renderer: MusicCarouselShelfRenderer
    ): ArtistSection? {
      return ArtistSection(
        title =
          renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
            ?: return null,
        items =
          renderer.contents
            .mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let { twoRowRenderer ->
                fromMusicTwoRowItemRenderer(twoRowRenderer)
              }
                ?: content.musicResponsiveListItemRenderer?.let { listItemRenderer ->
                  fromMusicResponsiveListItemRenderer(listItemRenderer)
                }
            }
            .ifEmpty { null } ?: return null,
        moreEndpoint =
          renderer.header.musicCarouselShelfBasicHeaderRenderer.moreContentButton
            ?.buttonRenderer
            ?.navigationEndpoint
            ?.browseEndpoint
      )
    }

    private fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? = ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.ARTIST_PAGE)

    private fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      TwoRowItemParser.parse(renderer, TwoRowItemLayout.ARTIST_PAGE)
  }
}
