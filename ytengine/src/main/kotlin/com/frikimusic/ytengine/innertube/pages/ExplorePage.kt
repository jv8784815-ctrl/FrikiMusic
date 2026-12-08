package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.AlbumItem

data class ExplorePage(
  val newReleaseAlbums: List<AlbumItem>,
  val moodAndGenres: List<MoodAndGenres.Item>,
)
