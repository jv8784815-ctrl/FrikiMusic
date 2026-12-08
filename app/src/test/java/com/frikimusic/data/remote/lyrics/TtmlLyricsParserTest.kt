package com.frikimusic.data.remote.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtmlLyricsParserTest {

    @Test
    fun `parses word-by-word TTML with start and end times`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body>
                <div>
                  <p begin="10.0s" end="13.0s">
                    <span begin="10.0s" end="10.5s">Hello </span><span begin="10.5s" end="11.0s">world</span>
                  </p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val lines = TtmlLyricsParser.parse(xml)

        assertEquals(1, lines.size)
        val line = lines[0]
        assertEquals(10_000L, line.timeMs)
        assertEquals("Hello world", line.text)
        assertEquals(2, line.words.size)
        assertEquals("Hello ", line.words[0].text)
        assertEquals(10_000L, line.words[0].startMs)
        assertEquals(10_500L, line.words[0].endMs)
        assertEquals("world", line.words[1].text)
        assertEquals(10_500L, line.words[1].startMs)
        assertEquals(11_000L, line.words[1].endMs)
    }

    @Test
    fun `returns empty list for invalid TTML instead of throwing`() {
        val lines = TtmlLyricsParser.parse("this is not xml at all <<<")
        assertTrue(lines.isEmpty())
    }

    @Test
    fun `line without word spans still gets a start time`() {
        val xml = """<tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="5.0s" end="7.0s">Plain line without words</p>
        </div></body></tt>"""

        val lines = TtmlLyricsParser.parse(xml)

        assertEquals(1, lines.size)
        assertEquals(5_000L, lines[0].timeMs)
        assertEquals("Plain line without words", lines[0].text)
        assertTrue(lines[0].words.isEmpty())
    }
}
