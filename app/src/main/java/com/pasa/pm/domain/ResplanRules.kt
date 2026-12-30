package com.pasa.pm.domain

object ResplanRules {
    fun overallStatus(estimates: List<TeamEstimate>): ProjectEstimateStatus {
        if (estimates.isEmpty()) return ProjectEstimateStatus.NO_TEAMS
        val closed = estimates.count { it.status.isClosed }
        return when {
            closed == estimates.size -> ProjectEstimateStatus.COMPLETE
            closed == 0 -> ProjectEstimateStatus.WAITING_ALL
            else -> ProjectEstimateStatus.PARTIAL
        }
    }

    fun applyDeadline(estimate: TeamEstimate, now: Long): TeamEstimate {
        if (estimate.status.isClosed) return estimate
        val deadline = estimate.deadlineAt ?: return estimate
        if (now > deadline) {
            if (estimate.status == TeamEstimateStatus.OVERDUE) return estimate
            return estimate.copy(
                previousOpenStatus = estimate.status,
                status = TeamEstimateStatus.OVERDUE,
            )
        }
        if (estimate.status == TeamEstimateStatus.OVERDUE) {
            val restored = estimate.previousOpenStatus.takeUnless { it == TeamEstimateStatus.OVERDUE }
                ?: TeamEstimateStatus.IN_PROGRESS
            return estimate.copy(status = restored)
        }
        return estimate
    }

    fun applyDeadlines(project: ResourceProject, now: Long): ResourceProject {
        return project.copy(estimates = project.estimates.map { applyDeadline(it, now) })
    }

    fun nextAction(project: ResourceProject): NextAction {
        if (project.estimates.isEmpty()) {
            return NextAction(
                title = "Добавить команды",
                detail = "Укажите, какие команды должны дать оценку по проекту ${project.number}.",
            )
        }
        val overdue = project.estimates.filter { it.status == TeamEstimateStatus.OVERDUE }
        if (overdue.isNotEmpty()) {
            val names = overdue.joinToString(", ") { it.teamName }
            return NextAction(
                title = "Напомнить просроченным командам",
                detail = "Дедлайн прошёл, ответа нет: $names.",
            )
        }
        val waitingRequest = project.estimates.filter { it.status == TeamEstimateStatus.REQUEST_SENT }
        if (waitingRequest.isNotEmpty()) {
            return NextAction(
                title = "Отписать в личку тем, кто не прислал оценку",
                detail = "Запрос уже отправлен: ${waitingRequest.joinToString(", ") { it.teamName }}.",
            )
        }
        val inProgress = project.estimates.filter { it.status == TeamEstimateStatus.IN_PROGRESS }
        if (inProgress.isNotEmpty()) {
            return NextAction(
                title = "Контролировать оценку",
                detail = "Команды ещё считают: ${inProgress.joinToString(", ") { it.teamName }}.",
            )
        }
        if (project.overallStatus == ProjectEstimateStatus.COMPLETE) {
            return NextAction(
                title = "Оценка завершена",
                detail = "Все команды закрыли оценку по проекту ${project.number}.",
            )
        }
        return NextAction(
            title = "Проверить статусы команд",
            detail = "Откройте проект и обновите статусы вовлечённых команд.",
        )
    }

    fun bottleneckReason(project: ResourceProject): String? {
        if (project.hasOverdue) {
            val names = project.estimates
                .filter { it.status == TeamEstimateStatus.OVERDUE }
                .joinToString(", ") { it.teamName }
            return "Просрочена оценка: $names"
        }
        val waiting = project.estimates.filter { !it.status.isClosed }
        if (waiting.isNotEmpty()) {
            return "Ждём оценку: ${waiting.joinToString(", ") { it.teamName }}"
        }
        if (project.estimates.isEmpty()) {
            return "Не выбраны команды для оценки"
        }
        return null
    }

    fun validateResult(status: TeamEstimateStatus, result: EstimateResult?) {
        if (status != TeamEstimateStatus.RECEIVED) return
        val hasComment = result?.comment?.isNotBlank() == true
        val hasLegacy = result != null && (result.hours != null || result.sprints != null || result.people != null)
        if (!hasComment && !hasLegacy) {
            throw PmException("Для полученной оценки укажите комментарий.")
        }
    }
}
