package com.samratvsn.sankalpa.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import com.samratvsn.sankalpa.domain.model.CardDocument
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.DocumentBlock
import com.samratvsn.sankalpa.domain.model.DocumentBlockType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextTest {

    @Test
    fun `plain text passes through unchanged`() {
        assertEquals("hello world", parseRichText("hello world").text)
    }

    @Test
    fun `bold italic and underline markers are stripped and styled`() {
        val raw = "A **bold** and *soft* and __under__ note"
        val parsed = parseRichText(raw)
        assertEquals("A bold and soft and under note", parsed.text)
        val boldStart = parsed.text.indexOf("bold")
        assertTrue(parsed.spanStyles.any {
            it.start == boldStart && it.end == boldStart + 4 && it.item.fontWeight == FontWeight.Bold
        })
        val italicStart = parsed.text.indexOf("soft")
        assertTrue(parsed.spanStyles.any {
            it.start == italicStart && it.end == italicStart + 4 && it.item.fontStyle == FontStyle.Italic
        })
        val underStart = parsed.text.indexOf("under")
        assertTrue(parsed.spanStyles.any {
            it.start == underStart && it.end == underStart + 5 && it.item.textDecoration == TextDecoration.Underline
        })
    }

    @Test
    fun `heading line strips hash marker and styles the line`() {
        val parsed = parseRichText("intro\n# My heading\nbody")
        assertEquals("intro\nMy heading\nbody", parsed.text)
        val start = parsed.text.indexOf("My heading")
        assertTrue(parsed.spanStyles.any {
            it.start == start && it.end == start + 10 && it.item.fontWeight == FontWeight.Bold
        })
    }

    @Test
    fun `unmatched markers stay literal`() {
        assertEquals("2 * 3 = 6", parseRichText("2 * 3 = 6").text)
        assertEquals("**open", parseRichText("**open").text)
    }

    @Test
    fun `inline format wraps selection and toggles it off`() {
        val initial = TextFieldValue("hello world", selection = TextRange(6, 11))
        val bolded = applyInlineFormat(initial, RichFormat.BOLD)
        assertEquals("hello **world**", bolded.text)
        assertEquals(TextRange(8, 13), bolded.selection)

        val unbolded = applyInlineFormat(bolded, RichFormat.BOLD)
        assertEquals("hello world", unbolded.text)
        assertEquals(TextRange(6, 11), unbolded.selection)
    }

    @Test
    fun `heading toggles at the current line start`() {
        val initial = TextFieldValue("line one\nline two", selection = TextRange(12, 12))
        val withHeading = applyHeadingFormat(initial)
        assertEquals("line one\n# line two", withHeading.text)
        val removed = applyHeadingFormat(withHeading)
        assertEquals("line one\nline two", removed.text)
    }

    @Test
    fun `empty annotated string for empty input`() {
        assertEquals(AnnotatedString(""), parseRichText(""))
    }

    @Test
    fun `strike through wraps selection and toggles off`() {
        val initial = TextFieldValue("hello world", selection = TextRange(6, 11))
        val struck = applyInlineFormat(initial, RichFormat.STRIKE)
        assertEquals("hello ~~world~~", struck.text)
        val unstruck = applyInlineFormat(struck, RichFormat.STRIKE)
        assertEquals("hello world", unstruck.text)
    }

    @Test
    fun `encoded document previews structured blocks without raw json`() {
        val encoded = CardDocumentCodec.encode(
            CardDocument(
                blocks = listOf(
                    DocumentBlock(type = DocumentBlockType.H1, text = "Goals"),
                    DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Done item", checked = true),
                    DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Open item", checked = false),
                    DocumentBlock(type = DocumentBlockType.BULLET, text = "Bullet item"),
                    DocumentBlock(type = DocumentBlockType.NUMBERED, text = "First"),
                    DocumentBlock(type = DocumentBlockType.QUOTE, text = "Quoted"),
                    DocumentBlock(type = DocumentBlockType.DIVIDER),
                    DocumentBlock(
                        type = DocumentBlockType.TABLE,
                        rows = listOf(listOf("A", "B"), listOf("1", "2")),
                    ),
                    DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = "A ~~struck~~ and [link](https://example.com)"),
                ),
            ),
        )

        val parsed = parseRichText(encoded)
        assertFalse(parsed.text.contains("skdoc1:"))
        assertTrue(parsed.text.contains("Goals"))
        assertTrue(parsed.text.contains("☑ Done item"))
        assertTrue(parsed.text.contains("☐ Open item"))
        assertTrue(parsed.text.contains("• Bullet item"))
        assertTrue(parsed.text.contains("1. First"))
        assertTrue(parsed.text.contains("▏ Quoted"))
        assertTrue(parsed.text.contains("A struck and link"))
        val struckStart = parsed.text.indexOf("struck")
        assertTrue(parsed.spanStyles.any {
            it.start == struckStart && it.end == struckStart + 6 && it.item.textDecoration == TextDecoration.LineThrough
        })
    }
}
