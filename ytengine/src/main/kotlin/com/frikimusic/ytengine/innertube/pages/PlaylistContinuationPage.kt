package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.SongItem

data class PlaylistContinuationPage(
  val songs: List<SongItem>,
  val continuation: String?,
)
