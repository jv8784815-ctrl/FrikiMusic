package com.frikimusic.ytengine.innertube.models.response

import com.frikimusic.ytengine.innertube.models.PlaylistPanelRenderer
import kotlinx.serialization.Serializable

@Serializable
data class GetQueueResponse(
  val queueDatas: List<QueueData>,
) {
  @Serializable
  data class QueueData(
    val content: PlaylistPanelRenderer.Content,
  )
}
