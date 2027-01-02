package com.samratvsn.sankalpa.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class DocumentBlockType {
    @SerialName("p") PARAGRAPH,
    @SerialName("h1") H1,
    @SerialName("h2") H2,
    @SerialName("cl") CHECKLIST,
    @SerialName("ul") BULLET,
    @SerialName("ol") NUMBERED,
    @SerialName("q") QUOTE,
    @SerialName("hr") DIVIDER,
    @SerialName("tb") TABLE,
}

@Serializable
data class DocumentBlock(
    @SerialName("t") val type: DocumentBlockType = DocumentBlockType.PARAGRAPH,
    @SerialName("x") val text: String = "",
    @SerialName("c") val checked: Boolean = false,
    @SerialName("r") val rows: List<List<String>> = emptyList(),
)

@Serializable
data class DocumentMetadata(
    @SerialName("i") val icon: String? = null,
    @SerialName("c") val cover: String? = null,
    @SerialName("p") val pinned: Boolean = false,
    @SerialName("si") val showIcon: Boolean = true,
    @SerialName("sc") val showCover: Boolean = true,
)

/**
 * Serializable block document stored inside the existing `cards.body` string column.
 * Keeping structure in `body` avoids a Room migration and keeps Card sync unchanged.
 */
@Serializable
data class CardDocument(
    @SerialName("v") val version: Int = 1,
    @SerialName("m") val metadata: DocumentMetadata = DocumentMetadata(),
    @SerialName("b") val blocks: List<DocumentBlock> = emptyList(),
)

object CardDocumentCodec {
    const val PREFIX = "skdoc1:"

    private val json = Json {
        encodeDefaults = false
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun encode(document: CardDocument): String =
        PREFIX + json.encodeToString(CardDocument.serializer(), document)

    /** Returns null when [raw] is not an encoded document (for example a legacy note). */
    fun decodeDocument(raw: String): CardDocument? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(PREFIX)) return null
        return runCatching {
            json.decodeFromString(CardDocument.serializer(), trimmed.removePrefix(PREFIX))
        }.getOrNull()
    }

    fun decodeOrLegacy(raw: String): CardDocument =
        decodeDocument(raw) ?: parseLegacyMarkdown(raw)

    /**
     * Backward-compatible reader for existing notes: headings, checklists, bullets,
     * numbered lists, quotes, dividers and simple markdown tables.
     */
    fun parseLegacyMarkdown(raw: String): CardDocument {
        if (raw.isBlank()) return CardDocument()
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val blocks = mutableListOf<DocumentBlock>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.isBlank() -> i++
                line.trim() == "---" || line.trim() == "***" || line.trim() == "___" -> {
                    blocks += DocumentBlock(type = DocumentBlockType.DIVIDER)
                    i++
                }
                line.startsWith("## ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.H2, text = line.removePrefix("## "))
                    i++
                }
                line.startsWith("# ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.H1, text = line.removePrefix("# "))
                    i++
                }
                line.startsWith("- [ ] ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.CHECKLIST, text = line.removePrefix("- [ ] "), checked = false)
                    i++
                }
                line.startsWith("- [x] ") || line.startsWith("- [X] ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.CHECKLIST, text = line.drop(6), checked = true)
                    i++
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.BULLET, text = line.drop(2))
                    i++
                }
                NUMBERED_PREFIX.containsMatchIn(line) -> {
                    val text = line.substringAfter(". ").trimStart()
                    blocks += DocumentBlock(type = DocumentBlockType.NUMBERED, text = text)
                    i++
                }
                line.startsWith("> ") -> {
                    blocks += DocumentBlock(type = DocumentBlockType.QUOTE, text = line.removePrefix("> "))
                    i++
                }
                line == ">" -> {
                    blocks += DocumentBlock(type = DocumentBlockType.QUOTE, text = "")
                    i++
                }
                looksLikeTableRow(line) -> {
                    val rows = mutableListOf<List<String>>()
                    var j = i
                    while (j < lines.size && looksLikeTableRow(lines[j])) {
                        val cells = splitTableRow(lines[j])
                        if (!isTableSeparator(cells)) rows += cells
                        j++
                    }
                    if (rows.size >= 2) {
                        blocks += DocumentBlock(type = DocumentBlockType.TABLE, rows = rows)
                    } else if (rows.size == 1) {
                        blocks += DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = lines[i])
                    }
                    i = j
                }
                else -> {
                    blocks += DocumentBlock(type = DocumentBlockType.PARAGRAPH, text = line)
                    i++
                }
            }
        }
        return CardDocument(blocks = blocks)
    }

    private val NUMBERED_PREFIX = Regex("^\\d+\\.\\s")

    private fun looksLikeTableRow(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= 2 && trimmed.startsWith("|") && trimmed.endsWith("|")
    }

    private fun splitTableRow(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    private fun isTableSeparator(cells: List<String>): Boolean =
        cells.isNotEmpty() && cells.all { cell -> cell.isNotEmpty() && cell.all { it == '-' || it == ':' || it == ' ' } }
}
