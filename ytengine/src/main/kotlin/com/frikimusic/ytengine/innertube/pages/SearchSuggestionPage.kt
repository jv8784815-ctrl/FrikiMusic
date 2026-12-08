package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.YTItem

object SearchSuggestionPage {
  fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? =
    if (renderer.isSong) {
      ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.SUGGESTION)
    } else {
      ResponsiveItemParser.parse(renderer, ResponsiveItemLayout.SUGGESTION)
    }
}
