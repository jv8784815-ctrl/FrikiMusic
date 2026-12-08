package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.MusicShelfRenderer
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.getItems
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

data class HistoryPage(
  val sections: List<HistorySection>?,
) {
  data class HistorySection(val title: String, val songs: List<SongItem>)

  companion object {
    fun fromMusicShelfRenderer(renderer: MusicShelfRenderer): HistorySection {
      return HistorySection(
        title = renderer.title?.runs?.firstOrNull()?.text!!,
        songs =
          renderer.contents?.getItems()?.mapNotNull { fromMusicResponsiveListItemRenderer(it) }!!
      )
    }

    private fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? = ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.HISTORY)
  }
}
