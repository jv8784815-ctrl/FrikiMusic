package com.frikimusic.ytengine.innertube.models.body

import com.frikimusic.ytengine.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class SubscribeBody(
  val channelIds: List<String>,
  val context: Context,
)
