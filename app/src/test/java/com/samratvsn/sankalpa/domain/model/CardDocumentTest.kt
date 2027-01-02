package com.samratvsn.sankalpa.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardDocumentTest {

    @Test
    fun `document round trips blocks and metadata`() {
        val document = CardDocument(
            metadata = DocumentMetadata(
                icon = "🎯",
                cover = "moss",
                pinned = true,
                showIcon = false,
                showCover = false,
            ),
            blocks = listOf(
                DocumentBlock(type = DocumentBlockType.H1, text = "2027 Goals"),
                DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Read daily", checked = true),
                DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Walk", checked = false),
                DocumentBlock(type = DocumentBlockType.BULLET, text = "One"),
                DocumentBlock(type = DocumentBlockType.NUMBERED, text = "First"),
                DocumentBlock(type = DocumentBlockType.QUOTE, text = "Stay curious"),
                DocumentBlock(type = DocumentBlockType.DIVIDER),
                DocumentBlock(
                    type = DocumentBlockType.TABLE,
                    rows = listOf(listOf("A", "B"), listOf("1", "2")),
                ),
                DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = "Body **bold**"),
            ),
        )

        val body = CardDocumentCodec.encode(document)
        assertTrue(body.startsWith(CardDocumentCodec.PREFIX))
        assertEquals(document, CardDocumentCodec.decodeDocument(body))
        assertEquals(document, CardDocumentCodec.decodeOrLegacy(body))
    }

    @Test
    fun `legacy markdown becomes structured blocks`() {
        val legacy = """
            # Heading
            ## Subheading
            - [x] Done
            - [ ] Todo
            - Bullet
            1. Numbered
            > Quote
            ---
        """.trimIndent()

        val document = CardDocumentCodec.decodeOrLegacy(legacy)
        assertEquals(
            listOf(
                DocumentBlock(type = DocumentBlockType.H1, text = "Heading"),
                DocumentBlock(type = DocumentBlockType.H2, text = "Subheading"),
                DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Done", checked = true),
                DocumentBlock(type = DocumentBlockType.CHECKLIST, text = "Todo", checked = false),
                DocumentBlock(type = DocumentBlockType.BULLET, text = "Bullet"),
                DocumentBlock(type = DocumentBlockType.NUMBERED, text = "Numbered"),
                DocumentBlock(type = DocumentBlockType.QUOTE, text = "Quote"),
                DocumentBlock(type = DocumentBlockType.DIVIDER),
            ),
            document.blocks,
        )
    }

    @Test
    fun `plain legacy text is not mistaken for an encoded document`() {
        assertNull(CardDocumentCodec.decodeDocument("plain note"))
        val document = CardDocumentCodec.decodeOrLegacy("plain note")
        assertEquals(
            listOf(DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = "plain note")),
            document.blocks,
        )
    }

    @Test
    fun `empty title-only document still encodes a non-blank body`() {
        val encoded = CardDocumentCodec.encode(CardDocument())
        assertTrue(encoded.isNotBlank())
        assertEquals(CardDocument(), CardDocumentCodec.decodeOrLegacy(encoded))
    }
}
