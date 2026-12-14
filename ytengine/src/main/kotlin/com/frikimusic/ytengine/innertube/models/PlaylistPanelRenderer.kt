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
data class PlaylistPanelRenderer(
  val title: String?,
  val titleText: Runs?,
  val shortBylineText: Runs?,
  val contents: List<Content>,
  val isInfinite: Boolean?,
  val numItemsToShow: Int?,
  val playlistId: String?,
  