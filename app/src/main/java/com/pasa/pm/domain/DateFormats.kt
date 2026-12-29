package com.pasa.pm.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object DateFormats {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    fun formatDate(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().format(dateFormatter)
    }

    fun formatDateTime(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDateTime().format(dateTimeFormatter)
    }

    fun parseDate(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDate.parse(trimmed, dateFormatter).atStartOfDay(zone).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun parseDeadline(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDate.parse(trimmed, dateFormatter)
                .atTime(LocalTime.of(23, 59, 59))
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun parseDateTime(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalDateTime.parse(trimmed, dateTimeFormatter).atZone(zone).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            parseDate(trimmed)
        }
    }

    fun isNextCalendarDayOrLater(fromEpochMs: Long, nowEpochMs: Long): Boolean {
        val fromDate = Instant.ofEpochMilli(fromEpochMs).atZone(zone).toLocalDate()
        val nowDate = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
        return nowDate.isAfter(fromDate)
    }
}
