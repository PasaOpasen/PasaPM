package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiringRulesTest {
    @Test
    fun interviewTimeMovesCandidateToFeedbackWait() {
        val candidate = candidate(
            status = HiringStatus.INTERVIEW_1,
            interview1At = 100,
            platformSynced = true,
        )
        val updated = HiringRules.applyInterviewTime(candidate, now = 100)
        assertEquals(HiringStatus.WAITING_FEEDBACK_1, updated.status)
        assertFalse(updated.platformSynced)
    }

    @Test
    fun secondInterviewTimeMovesCandidateToFeedbackWait() {
        val candidate = candidate(
            status = HiringStatus.INTERVIEW_2,
            interview2At = 50,
            platformSynced = true,
        )
        val updated = HiringRules.applyInterviewTime(candidate, now = 80)
        assertEquals(HiringStatus.WAITING_FEEDBACK_2, updated.status)
    }

    @Test
    fun waitingAndUnsyncedCandidatesAreBottlenecks() {
        val waiting = candidate(HiringStatus.WAITING_TEST, platformSynced = true)
        val unsynced = candidate(HiringStatus.NEW, platformSynced = false)
        val hired = candidate(HiringStatus.HIRED, platformSynced = true)
        assertTrue(waiting.isBottleneck)
        assertTrue(unsynced.isBottleneck)
        assertFalse(hired.isBottleneck)
        assertEquals("Ожидание тестового", HiringRules.bottleneckReason(waiting))
        assertEquals("Необходимо обновить на платформе найма", HiringRules.bottleneckReason(unsynced))
    }

    @Test
    fun rejectRequiresReason() {
        try {
            HiringRules.validateTransition(
                from = HiringStatus.NEW,
                to = HiringStatus.REJECTED,
                rejectReason = " ",
                interview1At = null,
                interview2At = null,
                interview1Interviewer = "",
                interview1Team = "",
                interview2Interviewer = "",
                interview2Team = "",
                feedback = "",
                automatic = false,
            )
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("причин"))
        }
    }

    @Test
    fun scheduledInterviewRequiresDateAndInterviewer() {
        try {
            HiringRules.validateTransition(
                from = HiringStatus.NEW,
                to = HiringStatus.INTERVIEW_1,
                rejectReason = "",
                interview1At = null,
                interview2At = null,
                interview1Interviewer = "",
                interview1Team = "",
                interview2Interviewer = "",
                interview2Team = "",
                feedback = "",
                automatic = false,
            )
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("собеседования 1"))
        }
    }

    @Test
    fun nextActionAsksToSyncPlatformFirst() {
        val candidate = candidate(HiringStatus.NEW, platformSynced = false)
        val action = HiringRules.nextAction(candidate)
        assertEquals("Обновить платформу найма", action.title)
    }

    @Test
    fun oldStatusesMapToNewFunnel() {
        assertEquals(HiringStatus.NEW, HiringStatus.parse("WAITING_LEADS"))
        assertEquals(HiringStatus.REJECTED, HiringStatus.parse("COMPANY_REJECTED"))
        assertEquals(HiringStatus.REJECTED, HiringStatus.parse("CANDIDATE_DECLINED"))
        assertEquals(HiringStatus.WAITING_TEST, HiringStatus.parse("TEST_IN_PROGRESS"))
    }

    private fun candidate(
        status: HiringStatus,
        interview1At: Long? = null,
        interview2At: Long? = null,
        platformSynced: Boolean,
    ) = Candidate(
        id = 1,
        fullName = "Иван Иванов",
        resumeReceivedAt = 1,
        interview1At = interview1At,
        interview2At = interview2At,
        status = status,
        platformSynced = platformSynced,
        grade = CandidateGrade.MIDDLE,
    )
}
