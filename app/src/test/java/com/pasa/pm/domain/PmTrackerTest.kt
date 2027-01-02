package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PmTrackerTest {
    @Test
    fun projectKeepsIndependentTeamStatuses() {
        val tracker = PmTracker()
        val first = tracker.addTeam("Кредиты ФЛ")
        val second = tracker.addTeam("Продукты КБ")
        val project = tracker.addProject("100", now = 10, teamIds = listOf(first.id, second.id), deadlineAt = 1000)
        val estimates = tracker.project(project.id).estimates
        tracker.updateEstimate(
            estimates.first { it.teamId == first.id }.id,
            TeamEstimateStatus.RECEIVED,
            deadlineAt = 1000,
            result = EstimateResult(hours = 40.0, people = 2.0),
            now = 13,
        )
        val updated = tracker.project(project.id)
        assertEquals(ProjectEstimateStatus.PARTIAL, updated.overallStatus)
        assertEquals(TeamEstimateStatus.RECEIVED, updated.estimates.first { it.teamId == first.id }.status)
        assertEquals(TeamEstimateStatus.REQUEST_SENT, updated.estimates.first { it.teamId == second.id }.status)
    }

    @Test
    fun createProjectAddsTeamsWithRequestSent() {
        val tracker = PmTracker()
        val team = tracker.addTeam("ЕПА + АПИ")
        val project = tracker.addProject(
            number = "101",
            now = 20,
            comment = "проверить API",
            teamIds = listOf(team.id),
        )
        val stored = tracker.project(project.id)
        assertEquals("101", stored.number)
        assertEquals("проверить API", stored.comment)
        assertEquals(null, stored.deadlineAt)
        assertEquals(TeamEstimateStatus.REQUEST_SENT, stored.estimates.single().status)
        assertEquals(20L, stored.estimates.single().requestSentAt)
    }

    @Test
    fun newCandidateStartsAsNewAndNeedsPlatformUpdate() {
        val tracker = PmTracker()
        val candidate = tracker.addCandidate("Анна", CandidateGrade.SENIOR, 10, "заметка", now = 10)
        assertEquals(HiringStatus.NEW, candidate.status)
        assertEquals(CandidateGrade.SENIOR, candidate.grade)
        assertFalse(candidate.platformSynced)
        assertTrue(tracker.urgentHiring().any { it.urgentKind == UrgentKind.PLATFORM })
    }

    @Test
    fun automaticTickMarksOverdueAndInterviewFeedback() {
        val tracker = PmTracker()
        val team = tracker.addTeam("ЕПА + АПИ")
        val project = tracker.addProject("200", now = 1, teamIds = listOf(team.id), deadlineAt = 50)
        val candidate = tracker.addCandidate("Анна", CandidateGrade.MIDDLE, 1, "", now = 3)
        tracker.changeCandidateStatus(
            id = candidate.id,
            status = HiringStatus.INTERVIEW_1,
            rejectReason = "",
            interview1At = 40,
            interview2At = null,
            interview1Interviewer = "Пётр",
            interview1Team = "Кредиты ФЛ",
            now = 6,
        )
        val changed = tracker.applyAutomatic(now = 60)
        assertTrue(changed)
        assertEquals(TeamEstimateStatus.OVERDUE, tracker.project(project.id).estimates.single().status)
        assertEquals(HiringStatus.WAITING_FEEDBACK_1, tracker.candidate(candidate.id).status)
        assertTrue(tracker.historyFor(HistoryKind.PROJECT, project.id).any { it.automatic })
        assertTrue(tracker.urgentResplans(60).isNotEmpty())
        assertTrue(tracker.urgentHiring().any { it.urgentKind == UrgentKind.FEEDBACK })
        assertTrue(tracker.urgentHiring().any { it.reason.contains("Пора узнать обратную связь") })
    }

    @Test
    fun profileChangeClearsPlatformMark() {
        val tracker = PmTracker()
        val candidate = tracker.addCandidate("Анна", CandidateGrade.JUNIOR, 1, "", now = 1)
        tracker.markPlatformSynced(candidate.id, true, now = 2)
        tracker.updateCandidateProfile(
            id = candidate.id,
            fullName = "Анна Петрова",
            grade = CandidateGrade.JUNIOR,
            addedAt = 1,
            notes = "новое",
            interview1At = null,
            interview2At = null,
            interview1Interviewer = "",
            interview1Team = "",
            interview2Interviewer = "",
            interview2Team = "",
            now = 3,
        )
        assertFalse(tracker.candidate(candidate.id).platformSynced)
    }

    @Test
    fun rejectStoresReasonAndDate() {
        val tracker = PmTracker()
        val candidate = tracker.addCandidate("Анна", CandidateGrade.MIDDLE, 1, "", now = 1)
        tracker.changeCandidateStatus(
            id = candidate.id,
            status = HiringStatus.REJECTED,
            rejectReason = "не подошёл грейд",
            interview1At = null,
            interview2At = null,
            now = 5,
        )
        val stored = tracker.candidate(candidate.id)
        assertEquals(HiringStatus.REJECTED, stored.status)
        assertEquals("не подошёл грейд", stored.rejectReason)
        assertEquals(5L, stored.rejectedAt)
    }

    @Test
    fun estimateCommentIsSavedBeforeResultIsReceived() {
        val tracker = PmTracker()
        val team = tracker.addTeam("Кредиты ФЛ")
        val project = tracker.addProject("110", now = 10, teamIds = listOf(team.id))
        val estimate = tracker.project(project.id).estimates.single()
        tracker.updateEstimate(
            estimate.id,
            TeamEstimateStatus.IN_PROGRESS,
            deadlineAt = null,
            result = EstimateResult(comment = "команда считает"),
            now = 12,
        )
        val stored = tracker.project(project.id).estimates.single()
        assertEquals(TeamEstimateStatus.IN_PROGRESS, stored.status)
        assertEquals("команда считает", stored.result?.comment)
        assertTrue(tracker.historyFor(HistoryKind.PROJECT, project.id).any { it.message.contains("команда считает") })
    }

    @Test
    fun rejectedCandidatesStayOutOfActiveHiringList() {
        val tracker = PmTracker()
        val active = tracker.addCandidate("Анна", CandidateGrade.MIDDLE, 1, "", now = 1)
        val rejected = tracker.addCandidate("Иван", CandidateGrade.SENIOR, 1, "", now = 2)
        tracker.changeCandidateStatus(
            id = rejected.id,
            status = HiringStatus.REJECTED,
            rejectReason = "сам отказался",
            interview1At = null,
            interview2At = null,
            now = 3,
        )
        val activeList = tracker.candidates().filterNot { it.status.isRejected }
        val rejectedList = tracker.candidates().filter { it.status.isRejected }
        assertEquals(listOf(active.id), activeList.map { it.id })
        assertEquals("Иван", rejectedList.single().fullName)
        assertEquals(CandidateGrade.SENIOR, rejectedList.single().grade)
        assertEquals(3L, rejectedList.single().rejectedAt)
        assertEquals("сам отказался", rejectedList.single().rejectReason)
    }

    @Test
    fun nextActionForEmptyProjectAsksToAddTeams() {
        val tracker = PmTracker()
        val project = tracker.addProject("300", now = 1)
        val action = ResplanRules.nextAction(tracker.project(project.id))
        assertEquals("Добавить команды", action.title)
    }
}
