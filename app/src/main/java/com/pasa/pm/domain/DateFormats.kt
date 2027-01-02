package com.pasa.pm.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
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

    fun daysUntil(deadlineEpochMs: Long, nowEpochMs: Long): Long {
        val deadline = Instant.ofEpochMilli(deadlineEpochMs).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(today, deadline)
    }

    fun deadlineHint(deadlineEpochMs: Long?, nowEpochMs: Long): String {
        if (deadlineEpochMs == null) return "Дедлайн не указан"
        val days = daysUntil(deadlineEpochMs, nowEpochMs)
        return when {
            days > 0L -> "Осталось ${daysLabel(days)}"
            days == 0L -> "Срок сегодня"
            else -> "Просрочен на ${daysLabel(-days)}"
        }
    }

    fun startOfDay(epochMs: Long): Long {
        return Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun datePickerUtcMillis(epochMs: Long): Long {
        return Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }

    fun deadlineFromDateMillis(dateEpochMs: Long): Long {
        return Instant.ofEpochMilli(dateEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
            .atTime(LocalTime.of(23, 59, 59))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    private fun daysLabel(days: Long): String {
        val n = days % 100
        val last = days % 10
        val word = when {
            n in 11..14 -> "дней"
            last == 1L -> "день"
            last in 2..4 -> "дня"
            else -> "дней"
        }
        return "$days $word"
    }
}
