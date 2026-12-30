package com.pasa.pm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardRulesTest {
    @Test
    fun metricsCountActiveOverdueAndWaiting() {
        val projects = listOf(
            project(1, "100", estimate(1, TeamEstimateStatus.REQUEST_SENT)),
            project(2, "200", estimate(2, TeamEstimateStatus.OVERDUE)),
            project(3, "300", estimate(3, TeamEstimateStatus.RECEIVED)),
        )
        val metrics = DashboardRules.metrics(projects, now = 10)
        assertEquals(2, metrics.active)
        assertEquals(1, metrics.overdue)
        assertEquals(2, metrics.waiting)
        assertTrue(metrics.urgent >= 1)
    }

    @Test
    fun pipelineCountsProjectsOnEachStage() {
        val projects = listOf(
            project(1, "100", estimate(1, TeamEstimateStatus.REQUEST_SENT), estimate(2, TeamEstimateStatus.IN_PROGRESS)),
            project(2, "200", estimate(3, TeamEstimateStatus.RECEIVED)),
        )
        val pipeline = DashboardRules.pipeline(projects).associate { it.status to it.projects }
        assertEquals(1, pipeline[TeamEstimateStatus.REQUEST_SENT])
        assertEquals(1, pipeline[TeamEstimateStatus.IN_PROGRESS])
        assertEquals(1, pipeline[TeamEstimateStatus.RECEIVED])
        assertEquals(0, pipeline[TeamEstimateStatus.OVERDUE])
    }

    @Test
    fun upcomingDeadlinesSkipClosedEstimates() {
        val projects = listOf(
            project(
                1,
                "100",
                estimate(1, TeamEstimateStatus.REQUEST_SENT, deadlineAt = 50),
                estimate(2, TeamEstimateStatus.RECEIVED, deadlineAt = 20),
            ),
        )
        val items = DashboardRules.upcomingDeadlines(projects, now = 10)
        assertEquals(1, items.size)
        assertEquals("Команда 1", items.single().teamName)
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
        result = if (status == TeamEstimateStatus.RECEIVED) EstimateResult(comment = "готово") else null,
    )

    private fun project(id: Long, number: String, vararg estimates: TeamEstimate) = ResourceProject(
        id = id,
        number = number,
        createdAt = 1,
        estimates = estimates.toList(),
    )
}
