package com.frikimusic.data.share

import android.content.Intent
import com.frikimusic.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Buzón del código de una playlist compartida que llegó por enlace (https://DOMINIO/p/CODIGO). */
object ShareLinkInbox {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending

    private val CODE = Regex("^[a-z0-9]{6,32}$")

    /** Si el intent es un enlace de playlist de nuestro dominio, guarda su código. */
    fun offer(intent: Intent?) {
        val data = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        if (BuildConfig.SHARE_HOST.isBlank() || !data.host.equals(BuildConfig.SHARE_HOST, ignoreCase = true)) return
        val segments = data.pathSegments
        if (segments.size < 2 || segments[0] != "p") return
        val code = segments[1].lowercase()
        if (CODE.matches(code)) _pending.value = code
    }

    fun consume() {
        _pending.value = null
    }
}
