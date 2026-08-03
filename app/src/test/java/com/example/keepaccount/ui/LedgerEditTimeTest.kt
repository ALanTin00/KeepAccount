package com.example.keepaccount.ui

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerEditTimeTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun editedOccurredAt_preservesOriginalTimeOnSameDate() {
        val original = millis(2026, 7, 18, 9, 23, 41)

        val result = editedOccurredAt(original, LocalDate.of(2026, 7, 18), zoneId)

        assertEquals(original, result)
    }

    @Test
    fun editedOccurredAt_movesOriginalTimeToNewDate() {
        val original = millis(2026, 7, 18, 9, 23, 41)
        val expected = millis(2026, 8, 3, 9, 23, 41)

        val result = editedOccurredAt(original, LocalDate.of(2026, 8, 3), zoneId)

        assertEquals(expected, result)
    }

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute, second)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
}
