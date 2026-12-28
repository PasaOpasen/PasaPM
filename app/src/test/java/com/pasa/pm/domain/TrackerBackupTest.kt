package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerBackupTest {
    @Test
    fun roundTripKeepsProjectsCandidatesAndHistory() {
        val tracker = PmTracker()
        tracker.seedDefaultTeams()
        val team = tracker.teams().first()
        val project = tracker.addProject("501", "Витрина", RequestSource.EMAIL, "письмо 28.12", now = 10)
        tracker.addTeamToProject(project.id, team.id, deadlineAt = 100, now = 11)
        val estimate = tracker.project(project.id).estimates.single()
        tracker.updateEstimate(
            estimate.id,
            TeamEstimateStatus.RECEIVED,
            deadlineAt = 100,
            result = EstimateResult(hours = 16.0, sprints = 2.0, people = 1.0, comment = "готово"),
            now = 12,
        )
        val candidate = tracker.addCandidate(
            "Анна \"Тест\"",
            "Аналитик",
            5,
            "Лид",
            "https://hire.local/anna",
            "заметка",
            now = 13,
        )
        tracker.changeCandidateStatus(
            candidate.id,
            HiringStatus.WAITING_LEADS,
            "",
            null,
            null,
            platformSynced = true,
            now = 14,
        )

        val encoded = TrackerBackup.encode(tracker.snapshot())
        val decoded = TrackerBackup.decode(encoded)
        val restored = PmTracker().also { it.restore(decoded) }

        assertEquals(tracker.projects().single().number, restored.projects().single().number)
        assertEquals(TeamEstimateStatus.RECEIVED, restored.project(project.id).estimates.single().status)
        assertEquals(16.0, restored.project(project.id).estimates.single().result?.hours)
        assertEquals("Анна \"Тест\"", restored.candidates().single().fullName)
        assertEquals(HiringStatus.WAITING_LEADS, restored.candidates().single().status)
        assertTrue(restored.historyFor(HistoryKind.CANDIDATE, candidate.id).isNotEmpty())
        assertEquals(tracker.snapshot().nextCandidateId, restored.snapshot().nextCandidateId)
    }

    @Test
    fun brokenFileDoesNotDecode() {
        try {
            TrackerBackup.decode("{это не копия")
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.isNotBlank())
        }
    }

    @Test
    fun unknownFormatIsRejected() {
        try {
            TrackerBackup.decode("""{"format": 99}""")
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("не понимает") || error.message!!.contains("нет поля"))
        }
    }
}
