package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.BrowseEndpoint
import com.frikimusic.ytengine.innertube.models.MusicCarouselShelfRenderer
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.SectionListRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.filterExplicit
import com.frikimusic.ytengine.innertube.models.filterVideoSongs
import com.frikimusic.ytengine.innertube.models.oddElements

data class HomePage(
  val chips: List<Chip>?,
  val sections: List<Section>,
  val continuation: String? = null,
) {
  data class Chip(
    val title: String,
    val endpoint: BrowseEndpoint?,
    val deselectEndPoint: BrowseEndpoint?,
  ) {
    companion object {
      fun fromChipCloudChipRenderer(
        renderer: SectionListRenderer.Header.ChipCloudRenderer.Chip
      ): Chip? {
        return Chip(
          title = renderer.chipCloudChipRenderer.text?.runs?.firstOrNull()?.text ?: return null,
          endpoint = renderer.chipCloudChipRenderer.navigationEndpoint.browseEndpoint,
          deselectEndPoint = renderer.chipCloudChipRenderer.onDeselectedCommand?.browseEndpoint,
        )
      }
    }
  }

  data class Section(
    val title: String,
    val label: String?,
    val thumbnail: String?,
    val endpoint: BrowseEndpoint?,
    val items: List<YTItem>,
  ) {
    companion object {
      fun fromMusicCarouselShelfRenderer(renderer: MusicCarouselShelfRenderer): Section? {
        return Section(
          title =
            renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
              ?: return null,
          label =
            renderer.header.musicCarouselShelfBasicHeaderRenderer.strapline
              ?.runs
              ?.firstOrNull()
              ?.text,
          thumbnail =
            renderer.header.musicCarouselShelfBasicHeaderRenderer.thumbnail
              ?.musicThumbnailRenderer
              ?.getThumbnailUrl(),
          endpoint =
            renderer.header.musicCarouselShelfBasicHeaderRenderer.moreContentButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.browseEndpoint,
          items =
            renderer.contents
              .mapNotNull { it.musicTwoRowItemRenderer }
              .mapNotNull { fromMusicTwoRowItemRenderer(it) }
              .ifEmpty {
                return null
              }
        )
      }

      private fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
        TwoRowItemParser.parse(renderer, TwoRowItemLayout.HOME)
    }
  }

  fun filterExplicit(enabled: Boolean = true) =
    if (enabled) {
      copy(sections = sections.map { it.copy(items = it.items.filterExplicit()) })
    } else this

  fun filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) {
      copy(
        sections =
          sections.map { section -> section.copy(items = section.items.filterVideoSongs(true)) }
      )
    } else this
}
