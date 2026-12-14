/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytengine.innertube.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class SectionListRenderer(
  val header: Header?,
  val contents: List<Content>?,
  val continuations: List<Continuation>?,
) {
  @Serializable
  data class Header(
    val chipCloudRenderer: ChipCloudRenderer?,
  ) {
    @Serializable
    data class ChipCloudRenderer(
      val chips: List<Chip>,
    ) {
      @Serializable
      data class Chip(
        val chipCloudChipRenderer: ChipCloudChipRenderer,
      ) {
        @Serializable
        data class ChipCloudChipRenderer(
          val isSelected: Boolean,
          val navigationEndpoint: NavigationEndpoint,
          val onDeselectedCommand: NavigationEndpoint? = null,
          
          val text: Runs?,
          val uniqueId: String?,
        )
      }
    }
  }

  @OptIn(ExperimentalSerializationApi::class)
  @Serializable
  data class Content(
    @JsonNames("musicImmersiveCarouselShelfRenderer")
    val musicCarouselShelfRenderer: MusicCarouselShelfRenderer?,
    val musicShelfRenderer: MusicShelfRenderer?,
    val musicCardShelfRenderer: MusicCardShelfRenderer?,
    val musicPlaylistShelfRenderer: MusicPlaylistShelfRenderer?,
    val musicDescriptionShelfRenderer: MusicDescriptionShelfRenderer?,
    val musicResponsiveHeaderRenderer: MusicResponsiveHeaderRenderer?,
    val musicEditablePlaylistDetailHeaderRenderer: MusicEditablePlaylistDetailHeaderRenderer?,
    val gridRenderer: GridRenderer?,
    val itemSectionRenderer: ItemSectio