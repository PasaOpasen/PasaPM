package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiringRulesTest {
    @Test
    fun interviewTimeMovesCandidateToFeedbackWait() {
        val candidate = candidate(
            status = HiringStatus.INTERVIEW_1_SCHEDULED,
            interview1At = 100,
            platformSynced = true,
        )
        val updated = HiringRules.applyInterviewTime(candidate, now = 100)
        assertEquals(HiringStatus.WAITING_INTERVIEW_1_FEEDBACK, updated.status)
        assertFalse(updated.platformSynced)
    }

    @Test
    fun secondInterviewTimeMovesCandidateToFeedbackWait() {
        val candidate = candidate(
            status = HiringStatus.INTERVIEW_2_SCHEDULED,
            interview2At = 50,
            platformSynced = true,
        )
        val updated = HiringRules.applyInterviewTime(candidate, now = 80)
        assertEquals(HiringStatus.WAITING_INTERVIEW_2_FEEDBACK, updated.status)
    }

    @Test
    fun waitingAndUnsyncedCandidatesAreBottlenecks() {
        val waiting = candidate(HiringStatus.WAITING_LEADS, platformSynced = true)
        val unsynced = candidate(HiringStatus.NEW_ON_PLATFORM, platformSynced = false)
        val hired = candidate(HiringStatus.HIRED, platformSynced = true)
        assertTrue(waiting.isBottleneck)
        assertTrue(unsynced.isBottleneck)
        assertFalse(hired.isBottleneck)
        assertEquals("Ожидание реакции лидов", HiringRules.bottleneckReason(waiting))
        assertEquals("Статус не отмечен на платформе найма", HiringRules.bottleneckReason(unsynced))
    }

    @Test
    fun rejectRequiresReason() {
        try {
            HiringRules.validateTransition(
                from = HiringStatus.WAITING_LEADS,
                to = HiringStatus.COMPANY_REJECTED,
                rejectReason = " ",
                interview1At = null,
                interview2At = null,
                automatic = false,
            )
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("причин"))
        }
    }

    @Test
    fun scheduledInterviewRequiresDate() {
        try {
            HiringRules.validateTransition(
                from = HiringStatus.WAITING_SLOT,
                to = HiringStatus.INTERVIEW_1_SCHEDULED,
                rejectReason = "",
                interview1At = null,
                interview2At = null,
                automatic = false,
            )
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("собеседования 1"))
        }
    }

    @Test
    fun nextActionAsksToSyncPlatformFirst() {
        val candidate = candidate(HiringStatus.WAITING_SLOT, platformSynced = false)
        val action = HiringRules.nextAction(candidate)
        assertEquals("Обновить платформу найма", action.title)
    }

    private fun candidate(
        status: HiringStatus,
        interview1At: Long? = null,
        interview2At: Long? = null,
        platformSynced: Boolean,
    ) = Candidate(
        id = 1,
        fullName = "Иван Иванов",
        vacancy = "Аналитик",
        resumeReceivedAt = 1,
        teamLead = "Пётр",
        platformUrl = "https://hire.local/1",
        interview1At = interview1At,
        interview2At = interview2At,
        status = status,
        platformSynced = platformSynced,
    )
}
