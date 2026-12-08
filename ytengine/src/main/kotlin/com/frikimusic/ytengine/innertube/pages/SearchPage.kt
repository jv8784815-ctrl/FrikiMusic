package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.splitBySeparator

data class SearchResult(
  val items: List<YTItem>,
  val continuation: String? = null,
)

object SearchPage {
  fun toYTItem(renderer: MusicResponsiveListItemRenderer): YTItem? {
    val secondaryLine = renderer.flexColumns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.splitBySeparator()
    if (secondaryLine == null) {
      println("[UPLOAD_DEBUG] SearchPage.toYTItem FAILED: secondaryLine is null for renderer: $renderer")
      return null
    }
    return if (renderer.isSong) {
      ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.SEARCH)
    } else {
      ResponsiveItemParser.parse(renderer, ResponsiveItemLayout.SEARCH)
    }
  }
}
