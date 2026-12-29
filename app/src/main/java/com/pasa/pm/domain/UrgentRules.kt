package com.pasa.pm.domain

object UrgentRules {
    fun resplanItems(projects: List<ResourceProject>, now: Long): List<UrgentItem> {
        return projects.flatMap { project -> itemsForProject(project, now) }
            .sortedWith(compareBy({ it.urgentKind.ordinal }, { it.title }))
    }

    fun hiringItems(candidates: List<Candidate>): List<UrgentItem> {
        return candidates.flatMap { itemsForCandidate(it) }
            .sortedWith(compareBy({ it.urgentKind.ordinal }, { it.title }))
    }

    fun itemsForProject(project: ResourceProject, now: Long): List<UrgentItem> {
        val items = mutableListOf<UrgentItem>()
        val overdue = project.estimates.filter { it.status == TeamEstimateStatus.OVERDUE }
        if (overdue.isNotEmpty()) {
            items += UrgentItem(
                kind = HistoryKind.PROJECT,
                entityId = project.id,
                title = project.number,
                subtitle = project.overallStatus.label,
                reason = "Просрочен дедлайн: ${overdue.joinToString(", ") { it.teamName }}",
                urgentKind = UrgentKind.OVERDUE,
            )
        }
        val reminderTeams = project.estimates.filter { estimate ->
            needsFollowUp(estimate, project.createdAt, now)
        }
        if (reminderTeams.isNotEmpty()) {
            items += UrgentItem(
                kind = HistoryKind.PROJECT,
                entityId = project.id,
                title = project.number,
                subtitle = project.overallStatus.label,
                reason = "Отписать в личку тем, кто не прислал оценку: ${reminderTeams.joinToString(", ") { it.teamName }}",
                urgentKind = UrgentKind.REMINDER,
            )
        }
        return items
    }

    fun itemsForCandidate(candidate: Candidate): List<UrgentItem> {
        val items = mutableListOf<UrgentItem>()
        if (candidate.status.needsInterviewFeedback) {
            val passedAt = HiringRules.interviewPassedAt(candidate)
            val dateText = passedAt?.let(DateFormats::formatDateTime) ?: "дата не указана"
            items += UrgentItem(
                kind = HistoryKind.CANDIDATE,
                entityId = candidate.id,
                title = candidate.fullName,
                subtitle = candidate.status.label,
                reason = "Пора узнать обратную связь по кандидату ${candidate.fullName} (собеседование прошло $dateText)",
                urgentKind = UrgentKind.FEEDBACK,
            )
        }
        if (!candidate.platformSynced) {
            items += UrgentItem(
                kind = HistoryKind.CANDIDATE,
                entityId = candidate.id,
                title = candidate.fullName,
                subtitle = candidate.status.label,
                reason = "Необходимо обновить на платформе найма",
                urgentKind = UrgentKind.PLATFORM,
            )
        }
        return items
    }

    fun needsFollowUp(estimate: TeamEstimate, projectCreatedAt: Long, now: Long): Boolean {
        if (estimate.status.isClosed || estimate.status == TeamEstimateStatus.OVERDUE) return false
        val sentAt = estimate.requestSentAt ?: projectCreatedAt
        return DateFormats.isNextCalendarDayOrLater(sentAt, now)
    }
}
