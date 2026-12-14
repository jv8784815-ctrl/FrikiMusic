/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytengine.innertube.models

import kotlinx.serialization.Serializable

@Serializable
data class NavigationEndpoint(
  val watchEndpoint: WatchEndpoint? = null,
  val watchPlaylistEndpoint: WatchEndpoint? = null,
  val browseEndpoint: BrowseEndpoint? = null,
  val searchEndpoint: SearchEndpoint? = null,
  val queueAddEndpoint: QueueAddEndpoint? = null,
  val shareEntityEndpoint: ShareEntityEndpoint? = null,
  val feedbackEndpoint: FeedbackEndpoint? = null,
  val urlEndpoint: UrlEndpoint? = null,
  val continuationCommand: ContinuationCommand? = null,
) {
  @Serializable
  data class ContinuationCommand(
    val token: String? = null,
  )

  val endpoint: Endpoint?
    get() =
      watchEndpoint
        ?: watchPlaylistEndpoint
        ?: browseEndpoint
        ?: searchEndpoint
        ?: queueAddEndpoint
        ?: shareEntityEndpoint

  val anyWatchEn