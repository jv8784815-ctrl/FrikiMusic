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
data class GridRenderer(
  val header: Header?,
  val items: List<Item>,
  val continuations: List<Continuation>?,
) {
  @Serializable
  data class Header(
    val gridHeaderRenderer: GridHeaderRenderer,
  ) {
    @Serializable
    data class GridH