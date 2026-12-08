package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class SearchBody(
  val context: Context,
  val query: String?,
  val params: String?,
)
