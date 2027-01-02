package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class DateFormatsTest {
    private val zone: ZoneId = ZoneId.systemDefault()

    @Test
    fun datePickerMillisKeepTheChosenCalendarDay() {
        val localDeadline = LocalDate.of(2026, 12, 30)
            .atTime(LocalTime.of(23, 59, 59))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val pickerMillis = DateFormats.datePickerUtcMillis(localDeadline)
        val utcDate = java.time.Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 30), utcDate)
        assertEquals(localDeadline, DateFormats.deadlineFromDateMillis(pickerMillis))
    }
}
