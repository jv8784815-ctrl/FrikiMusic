/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */



package com.frikimusic.canvas

import okhttp3.Interceptor
import okhttp3.Response

object CanvasRequestPolicy {
    private data class Hooks(
        val check: (CanvasSource) -> Unit,
        val intercept: (Interceptor.Chain, CanvasSource) -> Response,
    )

    @Volatile
    private var hooks = Hooks(
        check = {},
        intercept = { chain, _ -> chain.proceed(chain.request()) },
    )

    fun install(
        check: (CanvasSource) -> Unit,
        intercept: (Interceptor.Chain, CanvasSource) -> Response,
    ) {
        hooks = Hooks(check, intercept)
    }

    fun check(source: CanvasSource) = hooks.check(source)

    fun intercept(chain: Interceptor.Chain, source: CanvasSource): Response =
        hooks.intercept(chain, source)
}
