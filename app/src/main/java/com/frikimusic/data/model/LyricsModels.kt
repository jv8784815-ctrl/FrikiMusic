package com.frikimusic.data.model

data class LyricsLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricsWord> = emptyList(),
    val isInstrumental: Boolean = false,
    val translatedText: String? = null,
    /** True when the timestamp came from an LRC/TTML provider, not a plain-text fallback. */
    val isSynced: Boolean = false,
)

data class LyricsWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isBackground: Boolean = false,
)

data class LyricsResult(
    val plainLyrics: String?,
    val syncedLyrics: List<LyricsLine>?,
    val instrumental: Boolean,
    val source: String
)
