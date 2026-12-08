package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class GetQueueBody(
  val context: Context,
  val videoIds: List<String>?,
  val playlistId: String?,
)
