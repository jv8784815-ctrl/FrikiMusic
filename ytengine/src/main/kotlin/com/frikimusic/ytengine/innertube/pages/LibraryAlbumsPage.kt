package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer

data class LibraryAlbumsPage(
  val albums: List<AlbumItem>,
  val continuation: String?,
) {
  companion object {
    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      TwoRowAlbumParser.parse(renderer, TwoRowAlbumLayout.LIBRARY)
  }
}
