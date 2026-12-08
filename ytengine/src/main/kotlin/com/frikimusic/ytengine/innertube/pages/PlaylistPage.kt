package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

data class PlaylistPage(
  val playlist: PlaylistItem,
  val songs: List<SongItem>,
  val songsContinuation: String?,
  val continuation: String?,
  val related: List<YTItem>? = null,
) {
  companion object {
    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? = ResponsiveSongParser.parse(renderer, ResponsiveSongLayout.PLAYLIST)
  }
}
