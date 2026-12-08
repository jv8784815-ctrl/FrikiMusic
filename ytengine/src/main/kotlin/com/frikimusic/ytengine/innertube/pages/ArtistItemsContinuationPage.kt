package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.YTItem

data class ArtistItemsContinuationPage(
  val items: List<YTItem>,
  val continuation: String?,
)
