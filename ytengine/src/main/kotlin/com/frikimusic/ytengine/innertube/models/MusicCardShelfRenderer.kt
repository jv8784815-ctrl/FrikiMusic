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
data class MusicCardShelfRenderer(
  val title: Runs,
  val subtitle: Runs,
  val thumbnail: ThumbnailRenderer,
  val header: Header?,
  val contents: List<Content>?,
  val buttons: List<Button>,
  val onTap: NavigationEndpoint,
  val subtitleBadges: List<Badges>?,
) {
  @Serializable
  data class Header(
    val musicCardShelfHeaderBasicRenderer: MusicCardShelfHeaderBasicRenderer,
  ) {
 