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
data class Context(
  val client: Client,
  val thirdParty: ThirdParty? = null,
  val request: Request = Request(),
  val user: User = User()
) {
  @Serializable
  data class Client(
    val clientName: String,
    val clientVersion: String,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val androidSdkVersion: String? = null,
    val gl: String,
    val hl: String,
    val visitorData: String?,
  )

  @Serializable
  data class ThirdParty(
    val embedUrl: String,
  )

  @Serializable
  data class Request(
    