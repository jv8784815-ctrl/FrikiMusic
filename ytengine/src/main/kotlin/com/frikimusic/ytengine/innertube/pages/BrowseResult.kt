package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.filterExplicit
import com.frikimusic.ytengine.innertube.models.filterVideoSongs
import com.frikimusic.ytengine.innertube.models.filterYoutubeShorts

data class BrowseResult(
  val title: String?,
  val items: List<Item>,
) {
  data class Item(
    val title: String?,
    val items: List<YTItem>,
  )

  fun filterExplicit(enabled: Boolean = true) =
    if (enabled) {
      copy(
        items = GroupedItemFilter.apply(
          groups = items,
          entries = Item::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterExplicit() },
        ),
      )
    } else {
      this
    }

  fun filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) {
      copy(
        items = GroupedItemFilter.apply(
          groups = items,
          entries = Item::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterVideoSongs(true) },
        ),
      )
    } else {
      this
    }

  fun filterYoutubeShorts(enabled: Boolean = false) =
    if (enabled) {
      copy(
        items = GroupedItemFilter.apply(
          groups = items,
          entries = Item::items,
          replace = { group, filtered -> group.copy(items = filtered) },
          transform = { it.filterYoutubeShorts(true) },
        ),
      )
    } else {
      this
    }
}
