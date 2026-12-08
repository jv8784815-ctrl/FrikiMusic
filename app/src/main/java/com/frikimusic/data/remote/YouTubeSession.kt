package com.frikimusic.data.remote

data class YouTubeSession(
    val cookie: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val poToken: String? = null
) {
    val isAuthenticated: Boolean
        get() = cookie.split(';').any { it.trim().startsWith("SAPISID=") }

    fun normalized() = copy(
        cookie = cookie.trim(),
        visitorData = visitorData.clean(),
        dataSyncId = dataSyncId.clean()?.let { value ->
            when {
                "||" !in value -> value
                value.endsWith("||") -> value.substringBefore("||")
                else -> value.substringAfter("||")
            }
        },
        poToken = poToken.clean()
    )
}

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
