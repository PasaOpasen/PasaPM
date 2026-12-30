package com.pasa.pm.domain

data class ResplanMetrics(
    val active: Int,
    val urgent: Int,
    val overdue: Int,
    val waiting: Int,
)

data class PipelineCount(
    val status: TeamEstimateStatus,
    val projects: Int,
)

data class DeadlineItem(
    val projectId: Long,
    val projectNumber: String,
    val teamName: String,
    val deadlineAt: Long,
    val daysLeft: Long,
    val hint: String,
)

object DashboardRules {
    fun metrics(projects: List<ResourceProject>, now: Long): ResplanMetrics {
        val active = projects.count { it.overallStatus != ProjectEstimateStatus.COMPLETE }
        val overdue = projects.count { it.hasOverdue }
        val waiting = projects.count { project ->
            project.estimates.any { !it.status.isClosed }
        }
        val urgent = UrgentRules.resplanItems(projects, now).map { it.entityId }.toSet().size
        return ResplanMetrics(active = active, urgent = urgent, overdue = overdue, waiting = waiting)
    }

    fun pipeline(projects: List<ResourceProject>): List<PipelineCount> {
        return TeamEstimateStatus.entries.map { status ->
            PipelineCount(
                status = status,
                projects = projects.count { project -> project.estimates.any { it.status == status } },
            )
        }
    }

    fun upcomingDeadlines(projects: List<ResourceProject>, now: Long, limit: Int = 6): List<DeadlineItem> {
        return projects.flatMap { project ->
            project.estimates.mapNotNull { estimate ->
                val deadline = estimate.deadlineAt ?: return@mapNotNull null
                if (estimate.status.isClosed) return@mapNotNull null
                DeadlineItem(
                    projectId = project.id,
                    projectNumber = project.number,
                    teamName = estimate.teamName,
                    deadlineAt = deadline,
                    daysLeft = DateFormats.daysUntil(deadline, now),
                    hint = DateFormats.deadlineHint(deadline, now),
                )
            }
        }.sortedBy { it.deadlineAt }.take(limit)
    }

    fun recentUpdates(history: List<HistoryEntry>, limit: Int = 8): List<HistoryEntry> {
        return history.sortedByDescending { it.at }.take(limit)
    }
}
