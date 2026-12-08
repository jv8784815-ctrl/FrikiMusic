package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.YTItem

data class LibraryContinuationPage(
  val items: List<YTItem>,
  val continuation: String?,
)
