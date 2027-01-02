package com.samratvsn.sankalpa.ui.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DueDateTest {

    @Test
    fun `due date is stored at local start of day and round trips in negative offset zones`() {
        val zone = ZoneId.of("America/Los_Angeles")
        val millis = parseDueDateMillis("2027-01-15", zone)!!
        val localDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2027, 1, 15), localDate)
        assertEquals("2027-01-15", formatDueDateInput(millis, zone))
    }

    @Test
    fun `blank returns null and invalid dates are rejected`() {
        assertNull(parseDueDateMillis(""))
        assertNull(parseDueDateMillis("   "))
        assertNull(parseDueDateMillis("2027-13-01"))
        assertNull(parseDueDateMillis("2027-1-5"))
        assertNull(parseDueDateMillis("not-a-date"))
    }

    @Test
    fun `format handles null input`() {
        assertEquals("", formatDueDateInput(null))
    }
}
