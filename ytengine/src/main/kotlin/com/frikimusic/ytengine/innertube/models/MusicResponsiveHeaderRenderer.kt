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
data class MusicResponsiveHeaderRenderer(
  val thumbnail: ThumbnailRenderer?,
  val buttons: List<Button>,
  val title: Runs,
  val subtitle: Runs,
  val secondSubtitle: Runs?,
  val straplineTextOne: Runs?,
  val description: Runs? = null,
) {
  @Serializable
  data class Button(
    val mus