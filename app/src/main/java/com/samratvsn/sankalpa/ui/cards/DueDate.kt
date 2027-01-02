package com.samratvsn.sankalpa.ui.cards

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Parses a YYYY-MM-DD due date at local start of day so it matches display/overdue checks. */
internal fun parseDueDateMillis(text: String, zone: ZoneId = ZoneId.systemDefault()): Long? {
    if (text.isBlank()) return null
    return runCatching {
        LocalDate.parse(text.trim())
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()
}

internal fun formatDueDateInput(epochMillis: Long?, zone: ZoneId = ZoneId.systemDefault()): String =
    epochMillis?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString()
    } ?: ""
