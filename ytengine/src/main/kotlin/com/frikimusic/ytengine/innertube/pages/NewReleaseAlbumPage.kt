package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.MusicTwoRowItemRenderer

object NewReleaseAlbumPage {
  fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): AlbumItem? =
    TwoRowAlbumParser.parse(renderer, TwoRowAlbumLayout.RELEASES)
}
