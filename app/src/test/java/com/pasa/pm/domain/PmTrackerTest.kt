package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PmTrackerTest {
    @Test
    fun projectKeepsIndependentTeamStatuses() {
        val tracker = PmTracker()
        val first = tracker.addTeam("Кредиты ФЛ")
        val second = tracker.addTeam("Продукты КБ")
        val project = tracker.addProject("100", "Витрина", RequestSource.EXCEL, "выгрузка 01.02", now = 10)
        tracker.addTeamToProject(project.id, first.id, deadlineAt = 1000, now = 11)
        tracker.addTeamToProject(project.id, second.id, deadlineAt = 1000, now = 12)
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
    fun automaticTickMarksOverdueAndInterviewFeedback() {
        val tracker = PmTracker()
        val team = tracker.addTeam("ЕПА + АПИ")
        val project = tracker.addProject("200", "Шлюз", RequestSource.EMAIL, "письмо", now = 1)
        tracker.addTeamToProject(project.id, team.id, deadlineAt = 50, now = 2)
        val candidate = tracker.addCandidate("Анна", "Разработчик", 1, "Лид", "", "", now = 3)
        tracker.changeCandidateStatus(
            candidate.id,
            HiringStatus.WAITING_LEADS,
            "",
            null,
            null,
            platformSynced = true,
            now = 4,
        )
        tracker.changeCandidateStatus(
            candidate.id,
            HiringStatus.WAITING_SLOT,
            "",
            null,
            null,
            platformSynced = true,
            now = 5,
        )
        tracker.changeCandidateStatus(
            candidate.id,
            HiringStatus.INTERVIEW_1_SCHEDULED,
            "",
            interview1At = 40,
            interview2At = null,
            platformSynced = true,
            now = 6,
        )
        val changed = tracker.applyAutomatic(now = 60)
        assertTrue(changed)
        assertEquals(TeamEstimateStatus.OVERDUE, tracker.project(project.id).estimates.single().status)
        assertEquals(HiringStatus.WAITING_INTERVIEW_1_FEEDBACK, tracker.candidate(candidate.id).status)
        assertTrue(tracker.historyFor(HistoryKind.PROJECT, project.id).any { it.automatic })
        assertTrue(tracker.bottlenecks().isNotEmpty())
    }

    @Test
    fun manualStatusChangeRequiresPlatformMark() {
        val tracker = PmTracker()
        val candidate = tracker.addCandidate("Анна", "Разработчик", 1, "Лид", "", "", now = 1)
        try {
            tracker.changeCandidateStatus(
                candidate.id,
                HiringStatus.WAITING_LEADS,
                "",
                null,
                null,
                platformSynced = false,
                now = 2,
            )
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("платформе"))
        }
    }

    @Test
    fun nextActionForEmptyProjectAsksToAddTeams() {
        val tracker = PmTracker()
        val project = tracker.addProject("300", "Пустой", RequestSource.EMAIL, "", now = 1)
        val action = ResplanRules.nextAction(tracker.project(project.id))
        assertEquals("Добавить команды", action.title)
    }
}
