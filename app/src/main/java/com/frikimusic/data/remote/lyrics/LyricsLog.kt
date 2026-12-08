package com.frikimusic.data.remote.lyrics

import android.util.Log

 





internal object LyricsLog {
    fun d(tag: String, message: String) {
        runCatching { Log.d(tag, message) }
    }

    fun w(tag: String, message: String) {
        runCatching { Log.w(tag, message) }
    }
}
