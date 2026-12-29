package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class UrgentRulesTest {
    private val zone: ZoneId = ZoneId.systemDefault()

    @Test
    fun reminderAppearsNextCalendarDayIfEstimateMissing() {
        val sentAt = day(2026, 12, 28, 18)
        val sameDay = day(2026, 12, 28, 21)
        val nextDay = day(2026, 12, 29, 9)
        val estimate = TeamEstimate(
            id = 1,
            projectId = 1,
            teamId = 1,
            teamName = "Кредиты ФЛ",
            status = TeamEstimateStatus.REQUEST_SENT,
            requestSentAt = sentAt,
        )
        val project = ResourceProject(id = 1, number = "501", createdAt = sentAt, estimates = listOf(estimate))
        assertTrue(UrgentRules.resplanItems(listOf(project), sameDay).isEmpty())
        val items = UrgentRules.resplanItems(listOf(project), nextDay)
        assertEquals(1, items.size)
        assertEquals(UrgentKind.REMINDER, items.single().urgentKind)
        assertTrue(items.single().reason.contains("Отписать в личку"))
    }

    @Test
    fun overdueGoesToUrgentResplans() {
        val estimate = TeamEstimate(
            id = 1,
            projectId = 1,
            teamId = 1,
            teamName = "Продукты КБ",
            status = TeamEstimateStatus.OVERDUE,
            deadlineAt = 10,
            requestSentAt = 1,
        )
        val project = ResourceProject(id = 1, number = "777", createdAt = 1, estimates = listOf(estimate))
        val items = UrgentRules.resplanItems(listOf(project), now = 20)
        assertEquals(UrgentKind.OVERDUE, items.single().urgentKind)
    }

    @Test
    fun hiringUrgentShowsMissingFeedback() {
        val candidate = Candidate(
            id = 1,
            fullName = "Анна",
            resumeReceivedAt = 1,
            interview1At = 1,
            status = HiringStatus.WAITING_FEEDBACK_1,
            platformSynced = true,
        )
        val items = UrgentRules.hiringItems(listOf(candidate))
        assertEquals(UrgentKind.FEEDBACK, items.single().urgentKind)
        assertTrue(items.single().reason.contains("Пора узнать обратную связь по кандидату Анна"))
        assertTrue(items.single().reason.contains("собеседование прошло"))
    }

    @Test
    fun unsyncedCandidateGoesToUrgentHiring() {
        val candidate = Candidate(
            id = 2,
            fullName = "Иван",
            resumeReceivedAt = 1,
            status = HiringStatus.NEW,
            platformSynced = false,
        )
        val items = UrgentRules.hiringItems(listOf(candidate))
        assertEquals(UrgentKind.PLATFORM, items.single().urgentKind)
        assertEquals("Необходимо обновить на платформе найма", items.single().reason)
    }

    private fun day(year: Int, month: Int, day: Int, hour: Int): Long {
        return LocalDate.of(year, month, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    }
}
