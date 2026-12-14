/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.canvas

import java.text.Normalizer
import java.util.Locale

fun CanvasArtwork.matchesSongIdentity(song: String, artist: String): Boolean {
    val expectedTitle = song.artworkTitleKey()
    val expectedArtist = artist.artworkArtistKey()
    return expectedTitle.isNotEmpty() && expectedArtist.isNotEmpty() &&
        name.orEmpty().artworkTitleKey() == expectedTitle &&
        this.artist.orEmpty().artworkArtistKey() == expectedArtist
}

private fun String.artworkTitleKey(): String =
    dropGuestCredits()
        .dropDisplayLabels()
        .toComparableWords()

private fun String.artworkArtistKey(): String =
    substringBeforeCollaboration()
        .toComparableWords()

private fun String.dropGuestCredits(): String =
    replace(GUEST_CREDIT, " ")

private fun String.dropDisplayLabels(): String =
    replace(PRESENTATION_LABEL, " ")

private fun String.substringBeforeCollaboration(): String =
    COLLABORATOR_MARKER.find(this)?.let { take(it.range.first) } ?: this

private fun String.toComparableWords(): String {
    val decomposed = Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFKD)
    return buildString(decomposed.length) {
        var needsSpace = false
        decomposed.forEach { character ->
            when {
                Character.getType(character) == Character.NON_SPACING_MARK.toInt() ||
                    Character.getType(character) == Character.COMBINING_SPACING_MARK.toInt() ||
                    Character.getType(character) == Character.ENCLOSING_MARK.toInt() -> Unit
                character.isLetterOrDigit() -> {
                    if (needsSpace && isNotEmpty()) append(' ')
                    append(character)
                    needsSpace = false
                }
                else -> needsSpace = true
            }
        }
    }.trim()
}

private val GUEST_CREDIT =
    Regex("\\s*[\\[(](?:feat\\.?|ft\\.?|featuring|with)\\s+[^\\])]*[\\])]", RegexOption.IGNORE_CASE)

private val PRESENTATION_LABEL =
    Regex(
        "\\s*(?:[-–—:]\\s*)?[\\[(]?(?:official\\s+)?(?:music\\s+)?(?:lyric\\s+video|video|audio|lyrics?|visualizer|visualiser)[\\])]?$",
        RegexOption.IGNORE_CASE,
    )

private val COLLABORATOR_MARKER =
    Regex("(?:\\s*,\\s*|\\s*&\\s*|\\s+x\\s+|\\s+(?:feat\\.?|ft\\.?|featuring|with)\\s+)", RegexOption.IGNORE_CASE)
