package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class GetSearchSuggestionsBody(
  val context: Context,
  val input: String,
)
