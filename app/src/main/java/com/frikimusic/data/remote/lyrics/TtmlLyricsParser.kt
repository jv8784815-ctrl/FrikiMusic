package com.frikimusic.data.remote.lyrics

import com.frikimusic.data.model.LyricsLine
import com.frikimusic.data.model.LyricsWord
import org.w3c.dom.Element
import org.w3c.dom.Node
import javax.xml.parsers.DocumentBuilderFactory

private val TtmlWhitespaceRegex = Regex("\\s+")
private val ScriptsWithoutInterWordSpaces = setOf(
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HANGUL,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.THAI,
    Character.UnicodeScript.LAO,
    Character.UnicodeScript.MYANMAR,
    Character.UnicodeScript.KHMER,
)

object TtmlLyricsParser {
    fun parse(xml: String): List<LyricsLine> = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val elements = document.getElementsByTagName("*")
        // Si el archivo ya marca los espacios entre palabras (como lrc.red o Apple Music, que
        // trocean por sílabas: "en" + "tien" + "des"), nunca inventamos separadores nosotros.
        val documentMarksWordBreaks = documentMarksWordBreaks(elements)
        buildList {
            for (index in 0 until elements.length) {
                val paragraph = elements.item(index) as? Element ?: continue
                if (paragraph.localOrTagName() != "p") continue

                val startMs = parseTime(attribute(paragraph, "begin")) ?: continue
                val endMs = parseTime(attribute(paragraph, "end"))
                    ?: attribute(paragraph, "dur")?.let(::parseTime)?.let { startMs + it }
                    ?: startMs + 4_000L
                val words = mutableListOf<LyricsWord>()
                val text = StringBuilder()
                collectParagraphContent(paragraph, startMs, endMs, text, words, StringBuilder(), !documentMarksWordBreaks)
                val visibleText = text.toString().replace(TtmlWhitespaceRegex, " ").trim()
                if (visibleText.isNotEmpty()) {
                    add(
                        LyricsLine(
                            timeMs = startMs,
                            text = visibleText,
                            words = words.sortedBy(LyricsWord::startMs),
                            isSynced = true,
                        ),
                    )
                }
            }
        }.sortedBy(LyricsLine::timeMs)
    }.getOrElse { emptyList() }

    private fun collectParagraphContent(
        element: Element,
        lineStartMs: Long,
        lineEndMs: Long,
        text: StringBuilder,
        words: MutableList<LyricsWord>,
        pendingWhitespace: StringBuilder,
        allowInferredSeparators: Boolean,
    ) {
        val children = element.childNodes
        for (index in 0 until children.length) {
            when (val child = children.item(index)) {
                is org.w3c.dom.Text -> {
                    text.append(child.data)
                    // Keep whitespace-only DOM nodes too: they are the separators between
                    // adjacent TTML word spans and must survive the karaoke rendering path.
                    if (child.data.isNotEmpty()) pendingWhitespace.append(child.data)
                }
                is Element -> {
                    val childText = child.textContent.orEmpty()
                    if (child.localOrTagName() == "span") {
                        val startMs = parseTime(attribute(child, "begin"))?.normalize(lineStartMs, lineEndMs)
                            ?: lineStartMs
                        val endMs = parseTime(attribute(child, "end"))?.normalize(lineStartMs, lineEndMs)
                            ?: attribute(child, "dur")?.let(::parseTime)?.let { startMs + it }
                            ?: lineEndMs
                        if (childText.isNotEmpty()) {
                            val hasExplicitSeparator = pendingWhitespace.any(Char::isWhitespace)
                            val previousCharacter = words.lastOrNull()?.text?.lastOrNull { !it.isWhitespace() }
                                ?: text.lastOrNull { !it.isWhitespace() }
                            val nextCharacter = childText.firstOrNull { !it.isWhitespace() }
                            val insertWordSeparator = allowInferredSeparators &&
                                !hasExplicitSeparator &&
                                previousCharacter?.isLetterOrDigit() == true &&
                                nextCharacter?.isLetterOrDigit() == true &&
                                Character.UnicodeScript.of(previousCharacter.code) !in ScriptsWithoutInterWordSpaces &&
                                Character.UnicodeScript.of(nextCharacter.code) !in ScriptsWithoutInterWordSpaces
                            if (insertWordSeparator) text.append(' ')
                            words += LyricsWord(
                                buildString {
                                    append(pendingWhitespace)
                                    if (insertWordSeparator) append(' ')
                                    append(childText)
                                },
                                startMs,
                                endMs.coerceAtLeast(startMs),
                            )
                            pendingWhitespace.clear()
                        }
                        text.append(childText)
                    } else {
                        collectParagraphContent(child, lineStartMs, lineEndMs, text, words, pendingWhitespace, allowInferredSeparators)
                    }
                }
            }
        }
    }

    /**
     * True si en algún párrafo hay dos o más spans y entre ellos existe un espacio explícito
     * (nodo de texto con espacios o espacio al borde del span). En ese caso los spans que van
     * pegados son sílabas de una misma palabra.
     */
    private fun documentMarksWordBreaks(elements: org.w3c.dom.NodeList): Boolean {
        for (index in 0 until elements.length) {
            val paragraph = elements.item(index) as? Element ?: continue
            if (paragraph.localOrTagName() != "p") continue
            val spans = paragraph.getElementsByTagName("*")
            for (i in 0 until spans.length) {
                val span = spans.item(i) as? Element ?: continue
                if (span.localOrTagName() != "span") continue
                val own = span.textContent.orEmpty()
                if (own.isNotEmpty() && (own.first().isWhitespace() || own.last().isWhitespace())) return true
                val gap = span.nextSibling as? org.w3c.dom.Text ?: continue
                val following = gap.nextSibling as? Element ?: continue
                if (gap.data.isNotEmpty() && gap.data.all(Char::isWhitespace) && following.localOrTagName() == "span") return true
            }
        }
        return false
    }

    private fun Long.normalize(lineStartMs: Long, lineEndMs: Long): Long =
        if (this < lineStartMs && this <= lineEndMs - lineStartMs + 1_000L) lineStartMs + this else this

    private fun attribute(element: Element, suffix: String): String? {
        element.getAttribute(suffix).takeIf(String::isNotBlank)?.let { return it }
        val attributes = element.attributes ?: return null
        for (index in 0 until attributes.length) {
            val item = attributes.item(index) ?: continue
            if (item.nodeName.endsWith(":$suffix", ignoreCase = true)) return item.nodeValue?.trim()
        }
        return null
    }

    private fun Element.localOrTagName(): String = (localName ?: tagName).substringAfterLast(':').lowercase()

    private fun parseTime(raw: String?): Long? {
        val value = raw?.trim()?.lowercase()?.takeIf(String::isNotEmpty) ?: return null
        val unit = Regex("^([0-9]+(?:\\.[0-9]+)?)(ms|s|m|h)$").matchEntire(value)
        if (unit != null) {
            val amount = unit.groupValues[1].toDoubleOrNull() ?: return null
            return when (unit.groupValues[2]) {
                "ms" -> amount.toLong()
                "s" -> (amount * 1_000).toLong()
                "m" -> (amount * 60_000).toLong()
                else -> (amount * 3_600_000).toLong()
            }
        }
        val clock = value.trimEnd { it.isLetter() }.split(':')
        return when (clock.size) {
            2 -> ((clock[0].toDoubleOrNull() ?: return null) * 60_000 + (clock[1].toDoubleOrNull() ?: return null) * 1_000).toLong()
            3 -> ((clock[0].toDoubleOrNull() ?: return null) * 3_600_000 + (clock[1].toDoubleOrNull() ?: return null) * 60_000 + (clock[2].toDoubleOrNull() ?: return null) * 1_000).toLong()
            else -> value.toDoubleOrNull()?.times(1_000)?.toLong()
        }
    }
}
