package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResplanRulesTest {
    @Test
    fun overallStatusWaitsForAllTeams() {
        val estimates = listOf(
            estimate(1, TeamEstimateStatus.REQUEST_SENT),
            estimate(2, TeamEstimateStatus.IN_PROGRESS),
        )
        assertEquals(ProjectEstimateStatus.WAITING_ALL, ResplanRules.overallStatus(estimates))
    }

    @Test
    fun overallStatusIsPartialWhenSomeTeamsClosed() {
        val estimates = listOf(
            estimate(1, TeamEstimateStatus.RECEIVED),
            estimate(2, TeamEstimateStatus.REQUEST_SENT),
        )
        assertEquals(ProjectEstimateStatus.PARTIAL, ResplanRules.overallStatus(estimates))
    }

    @Test
    fun overallStatusCompletesWhenEveryTeamClosed() {
        val estimates = listOf(
            estimate(1, TeamEstimateStatus.RECEIVED),
            estimate(2, TeamEstimateStatus.NOT_NEEDED),
        )
        assertEquals(ProjectEstimateStatus.COMPLETE, ResplanRules.overallStatus(estimates))
    }

    @Test
    fun deadlineMarksOpenEstimateOverdue() {
        val estimate = estimate(1, TeamEstimateStatus.IN_PROGRESS, deadlineAt = 100)
        val updated = ResplanRules.applyDeadline(estimate, now = 101)
        assertEquals(TeamEstimateStatus.OVERDUE, updated.status)
        assertEquals(TeamEstimateStatus.IN_PROGRESS, updated.previousOpenStatus)
    }

    @Test
    fun receivedEstimateDoesNotBecomeOverdue() {
        val estimate = estimate(1, TeamEstimateStatus.RECEIVED, deadlineAt = 100)
        val updated = ResplanRules.applyDeadline(estimate, now = 200)
        assertEquals(TeamEstimateStatus.RECEIVED, updated.status)
    }

    @Test
    fun extendedDeadlineRestoresPreviousStatus() {
        val overdue = estimate(1, TeamEstimateStatus.OVERDUE, deadlineAt = 300)
            .copy(previousOpenStatus = TeamEstimateStatus.REQUEST_SENT)
        val updated = ResplanRules.applyDeadline(overdue, now = 200)
        assertEquals(TeamEstimateStatus.REQUEST_SENT, updated.status)
    }

    @Test
    fun receivedStatusRequiresResult() {
        try {
            ResplanRules.validateResult(TeamEstimateStatus.RECEIVED, EstimateResult())
            throw AssertionError("Ожидалась ошибка")
        } catch (error: PmException) {
            assertTrue(error.message!!.contains("оценк"))
        }
    }

    @Test
    fun bottleneckDetectsWaitingAndOverdueProjects() {
        val waiting = project(estimate(1, TeamEstimateStatus.REQUEST_SENT))
        val overdue = project(estimate(1, TeamEstimateStatus.OVERDUE))
        val done = project(
            estimate(1, TeamEstimateStatus.RECEIVED),
            estimate(2, TeamEstimateStatus.NOT_NEEDED),
        )
        assertTrue(waiting.isBottleneck)
        assertTrue(overdue.hasOverdue)
        assertFalse(done.isBottleneck)
        assertEquals("Просрочена оценка: Команда 1", ResplanRules.bottleneckReason(overdue))
    }

    private fun estimate(
        id: Long,
        status: TeamEstimateStatus,
        deadlineAt: Long? = null,
    ) = TeamEstimate(
        id = id,
        projectId = 1,
        teamId = id,
        teamName = "Команда $id",
        status = status,
        deadlineAt = deadlineAt,
        result = if (status == TeamEstimateStatus.RECEIVED) EstimateResult(hours = 8.0) else null,
    )

    private fun project(vararg estimates: TeamEstimate) = ResourceProject(
        id = 1,
        number = "P-1",
        name = "Тест",
        source = RequestSource.EMAIL,
        sourceRef = "письмо",
        createdAt = 1,
        estimates = estimates.toList(),
    )
}
