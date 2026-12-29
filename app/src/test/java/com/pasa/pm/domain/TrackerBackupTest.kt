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
        val project = tracker.addProject("501", now = 10, comment = "витрина", teamIds = listOf(team.id), deadlineAt = 100)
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
            CandidateGrade.MIDDLE,
            5,
            "заметка",
            now = 13,
        )
        tracker.changeCandidateStatus(
            id = candidate.id,
            status = HiringStatus.INTERVIEW_1,
            rejectReason = "",
            interview1At = 20,
            interview2At = null,
            interview1Interviewer = "Пётр",
            interview1Team = "Кредиты ФЛ",
            now = 14,
        )

        val encoded = TrackerBackup.encode(tracker.snapshot())
        val decoded = TrackerBackup.decode(encoded)
        val restored = PmTracker().also { it.restore(decoded) }

        assertEquals(tracker.projects().single().number, restored.projects().single().number)
        assertEquals("витрина", restored.projects().single().comment)
        assertEquals(TeamEstimateStatus.RECEIVED, restored.project(project.id).estimates.single().status)
        assertEquals(16.0, restored.project(project.id).estimates.single().result?.hours)
        assertEquals("Анна \"Тест\"", restored.candidates().single().fullName)
        assertEquals(HiringStatus.INTERVIEW_1, restored.candidates().single().status)
        assertEquals("Пётр", restored.candidates().single().interview1Interviewer)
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
    fun oldBackupWithoutNewFieldsStillDecodes() {
        val decoded = TrackerBackup.decode(
            """
            {
              "format": 1,
              "nextTeamId": 2,
              "nextProjectId": 2,
              "nextEstimateId": 2,
              "nextCandidateId": 1,
              "nextHistoryId": 1,
              "teams": [{"id":1,"name":"Кредиты ФЛ"}],
              "projects": [{
                "id": 1,
                "number": "501",
                "name": "Витрина",
                "source": "EMAIL",
                "sourceRef": "письмо",
                "createdAt": 10,
                "estimates": [{
                  "id": 1,
                  "projectId": 1,
                  "teamId": 1,
                  "teamName": "Кредиты ФЛ",
                  "status": "REQUEST_SENT",
                  "deadlineAt": null,
                  "previousOpenStatus": "REQUEST_SENT",
                  "result": null
                }]
              }],
              "candidates": [],
              "history": []
            }
            """.trimIndent(),
        )
        assertEquals("501", decoded.projects.single().number)
        assertEquals("Витрина", decoded.projects.single().name)
        assertEquals("", decoded.projects.single().comment)
        assertEquals(null, decoded.projects.single().estimates.single().requestSentAt)
    }

    @Test
    fun oldCandidateStatusStillDecodes() {
        val decoded = TrackerBackup.decode(
            """
            {
              "format": 1,
              "nextTeamId": 1,
              "nextProjectId": 1,
              "nextEstimateId": 1,
              "nextCandidateId": 2,
              "nextHistoryId": 1,
              "teams": [],
              "projects": [],
              "candidates": [{
                "id": 1,
                "fullName": "Анна",
                "vacancy": "Аналитик",
                "resumeReceivedAt": 5,
                "teamLead": "Лид",
                "platformUrl": "",
                "interview1At": null,
                "interview2At": null,
                "status": "COMPANY_REJECTED",
                "rejectReason": "нет ставки",
                "platformSynced": true,
                "notes": ""
              }],
              "history": []
            }
            """.trimIndent(),
        )
        assertEquals(HiringStatus.REJECTED, decoded.candidates.single().status)
        assertEquals("нет ставки", decoded.candidates.single().rejectReason)
        assertEquals("Аналитик", decoded.candidates.single().vacancy)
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
