package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator

data class RelatedPage(
  val songs: List<SongItem>,
  val albums: List<AlbumItem>,
  val artists: List<ArtistItem>,
  val playlists: List<PlaylistItem>,
) {
  companion object {
    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? = ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.RELATED)

    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      TwoRowItemParser.parse(renderer, TwoRowItemLayout.RELATED)
  }
}
