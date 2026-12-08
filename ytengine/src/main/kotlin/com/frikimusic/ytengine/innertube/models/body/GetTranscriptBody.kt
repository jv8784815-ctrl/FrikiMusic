package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class GetTranscriptBody(
  val context: Context,
  val params: String,
)
