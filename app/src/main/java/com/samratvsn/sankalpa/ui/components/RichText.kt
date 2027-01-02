package com.samratvsn.sankalpa.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.samratvsn.sankalpa.domain.model.CardDocument
import com.samratvsn.sankalpa.domain.model.CardDocumentCodec
import com.samratvsn.sankalpa.domain.model.DocumentBlock
import com.samratvsn.sankalpa.domain.model.DocumentBlockType

/**
 * Renders Cards for previews and share cards. Existing notes still use the small
 * Markdown-like markup (`# `, `**bold**`, `*italic*`, `__underline__`); new notes
 * store a [CardDocument] inside the same body string and render block structure here.
 */
fun parseRichText(raw: String): AnnotatedString = buildAnnotatedString {
    val document = CardDocumentCodec.decodeDocument(raw)
    if (document != null) appendDocument(document) else appendBlock(raw)
}

private fun AnnotatedString.Builder.appendDocument(document: CardDocument) {
    var first = true
    var numberedIndex = 0
    document.blocks.forEach { block ->
        if (!first) append('\n')
        first = false
        when (block.type) {
            DocumentBlockType.H1 -> {
                numberedIndex = 0
                pushStyle(SpanStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp))
                appendInline(block.text)
                pop()
            }
            DocumentBlockType.H2 -> {
                numberedIndex = 0
                pushStyle(SpanStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp))
                appendInline(block.text)
                pop()
            }
            DocumentBlockType.PARAGRAPH -> {
                numberedIndex = 0
                appendInline(block.text)
            }
            DocumentBlockType.CHECKLIST -> {
                numberedIndex = 0
                append(if (block.checked) "☑ " else "☐ ")
                pushStyle(
                    SpanStyle(
                        textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                    ),
                )
                appendInline(block.text)
                pop()
            }
            DocumentBlockType.BULLET -> {
                numberedIndex = 0
                append("• ")
                appendInline(block.text)
            }
            DocumentBlockType.NUMBERED -> {
                numberedIndex++
                append("$numberedIndex. ")
                appendInline(block.text)
            }
            DocumentBlockType.QUOTE -> {
                numberedIndex = 0
                append("▏ ")
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInline(block.text)
                pop()
            }
            DocumentBlockType.DIVIDER -> {
                numberedIndex = 0
                append("────────")
            }
            DocumentBlockType.TABLE -> {
                numberedIndex = 0
                append(renderTable(block))
            }
        }
    }
}

private fun renderTable(block: DocumentBlock): String =
    block.rows.joinToString("\n") { row -> row.joinToString(" | ") }

private fun AnnotatedString.Builder.appendBlock(text: String) {
    var i = 0
    var atLineStart = true
    while (i < text.length) {
        if (atLineStart && text.startsWith("# ", i)) {
            val lineEnd = text.indexOf('\n', i).let { if (it == -1) text.length else it }
            val heading = text.substring(i + 2, lineEnd)
            val style = SpanStyle(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
            )
            pushStyle(style)
            appendInline(heading)
            pop()
            i = lineEnd
            atLineStart = false
            continue
        }
        val ch = text[i]
        if (ch == '\n') {
            append('\n')
            i++
            atLineStart = true
            continue
        }
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInline(text.substring(i + 2, end))
                pop()
                i = end + 2
                atLineStart = false
                continue
            }
        }
        if (text.startsWith("__", i)) {
            val end = text.indexOf("__", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                appendInline(text.substring(i + 2, end))
                pop()
                i = end + 2
                atLineStart = false
                continue
            }
        }
        if (ch == '*') {
            val end = text.indexOf('*', i + 1)
            if (end > i + 1) {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInline(text.substring(i + 1, end))
                pop()
                i = end + 1
                atLineStart = false
                continue
            }
        }
        append(ch)
        i++
        atLineStart = false
    }
}

private fun AnnotatedString.Builder.appendInline(text: String) {
    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInline(text.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }
        if (text.startsWith("__", i)) {
            val end = text.indexOf("__", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                appendInline(text.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }
        if (text.startsWith("~~", i)) {
            val end = text.indexOf("~~", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                appendInline(text.substring(i + 2, end))
                pop()
                i = end + 2
                continue
            }
        }
        if (text[i] == '[') {
            val close = text.indexOf(']', i + 1)
            if (close > i + 1 && close + 1 < text.length && text[close + 1] == '(') {
                val end = text.indexOf(')', close + 2)
                if (end > close + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                    appendInline(text.substring(i + 1, close))
                    pop()
                    i = end + 1
                    continue
                }
            }
        }
        if (text[i] == '*') {
            val end = text.indexOf('*', i + 1)
            if (end > i + 1) {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInline(text.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}
