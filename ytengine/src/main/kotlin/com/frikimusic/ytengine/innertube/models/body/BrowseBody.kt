package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class BrowseBody(
  val context: Context,
  val browseId: String?,
  val params: String?,
  val continuation: String?
)
