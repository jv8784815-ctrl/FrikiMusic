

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
