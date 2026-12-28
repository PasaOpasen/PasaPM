package com.pasa.pm.domain

data class TrackerSnapshot(
    val teams: List<Team>,
    val projects: List<ResourceProject>,
    val candidates: List<Candidate>,
    val history: List<HistoryEntry>,
    val nextTeamId: Long,
    val nextProjectId: Long,
    val nextEstimateId: Long,
    val nextCandidateId: Long,
    val nextHistoryId: Long,
)

class PmTracker {
    private val teams = linkedMapOf<Long, Team>()
    private val projects = linkedMapOf<Long, ResourceProject>()
    private val candidates = linkedMapOf<Long, Candidate>()
    private val history = mutableListOf<HistoryEntry>()
    private var nextTeamId = 1L
    private var nextProjectId = 1L
    private var nextEstimateId = 1L
    private var nextCandidateId = 1L
    private var nextHistoryId = 1L

    fun snapshot(): TrackerSnapshot = TrackerSnapshot(
        teams = teams.values.toList(),
        projects = projects.values.toList(),
        candidates = candidates.values.toList(),
        history = history.toList(),
        nextTeamId = nextTeamId,
        nextProjectId = nextProjectId,
        nextEstimateId = nextEstimateId,
        nextCandidateId = nextCandidateId,
        nextHistoryId = nextHistoryId,
    )

    fun restore(snapshot: TrackerSnapshot) {
        teams.clear()
        projects.clear()
        candidates.clear()
        history.clear()
        snapshot.teams.forEach { teams[it.id] = it }
        snapshot.projects.forEach { projects[it.id] = it }
        snapshot.candidates.forEach { candidates[it.id] = it }
        history.addAll(snapshot.history)
        nextTeamId = snapshot.nextTeamId
        nextProjectId = snapshot.nextProjectId
        nextEstimateId = snapshot.nextEstimateId
        nextCandidateId = snapshot.nextCandidateId
        nextHistoryId = snapshot.nextHistoryId
    }

    fun seedDefaultTeams() {
        if (teams.isNotEmpty()) return
        listOf("Кредиты ФЛ", "Продукты КБ", "ЕПА + АПИ").forEach { addTeam(it) }
    }

    fun teams(): List<Team> = teams.values.sortedBy { it.name.lowercase() }

    fun projects(): List<ResourceProject> = projects.values.sortedByDescending { it.createdAt }

    fun candidates(): List<Candidate> = candidates.values.sortedByDescending { it.resumeReceivedAt }

    fun project(id: Long): ResourceProject = projects[id] ?: throw PmException("Проект не найден.")

    fun candidate(id: Long): Candidate = candidates[id] ?: throw PmException("Кандидат не найден.")

    fun historyFor(kind: HistoryKind, entityId: Long): List<HistoryEntry> {
        return history.filter { it.kind == kind && it.entityId == entityId }.sortedByDescending { it.at }
    }

    fun addTeam(name: String): Team {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw PmException("Имя команды не может быть пустым.")
        if (teams.values.any { it.name.equals(trimmed, ignoreCase = true) }) {
            throw PmException("Команда с таким именем уже есть.")
        }
        val team = Team(nextTeamId++, trimmed)
        teams[team.id] = team
        return team
    }

    fun renameTeam(id: Long, name: String): Team {
        val current = teams[id] ?: throw PmException("Команда не найдена.")
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw PmException("Имя команды не может быть пустым.")
        if (teams.values.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) }) {
            throw PmException("Команда с таким именем уже есть.")
        }
        val updated = current.copy(name = trimmed)
        teams[id] = updated
        projects.replaceAll { _, project ->
            project.copy(
                estimates = project.estimates.map { estimate ->
                    if (estimate.teamId == id) estimate.copy(teamName = trimmed) else estimate
                },
            )
        }
        return updated
    }

    fun deleteTeam(id: Long) {
        if (projects.values.any { project -> project.estimates.any { it.teamId == id } }) {
            throw PmException("Команду нельзя удалить, пока она участвует в оценке проекта.")
        }
        if (teams.remove(id) == null) throw PmException("Команда не найдена.")
    }

    fun addProject(
        number: String,
        name: String,
        source: RequestSource,
        sourceRef: String,
        now: Long,
    ): ResourceProject {
        val trimmedNumber = number.trim()
        val trimmedName = name.trim()
        if (trimmedNumber.isEmpty()) throw PmException("Укажите номер проекта.")
        if (trimmedName.isEmpty()) throw PmException("Укажите название проекта.")
        if (projects.values.any { it.number.equals(trimmedNumber, ignoreCase = true) }) {
            throw PmException("Проект с таким номером уже есть.")
        }
        val project = ResourceProject(
            id = nextProjectId++,
            number = trimmedNumber,
            name = trimmedName,
            source = source,
            sourceRef = sourceRef.trim(),
            createdAt = now,
        )
        projects[project.id] = project
        addHistory(HistoryKind.PROJECT, project.id, now, "Создан проект ${project.number} «${project.name}».")
        return project
    }

    fun updateProject(
        id: Long,
        number: String,
        name: String,
        source: RequestSource,
        sourceRef: String,
        now: Long,
    ): ResourceProject {
        val current = project(id)
        val trimmedNumber = number.trim()
        val trimmedName = name.trim()
        if (trimmedNumber.isEmpty()) throw PmException("Укажите номер проекта.")
        if (trimmedName.isEmpty()) throw PmException("Укажите название проекта.")
        if (projects.values.any { it.id != id && it.number.equals(trimmedNumber, ignoreCase = true) }) {
            throw PmException("Проект с таким номером уже есть.")
        }
        val updated = current.copy(
            number = trimmedNumber,
            name = trimmedName,
            source = source,
            sourceRef = sourceRef.trim(),
        )
        projects[id] = updated
        addHistory(HistoryKind.PROJECT, id, now, "Обновлены данные проекта.")
        return updated
    }

    fun deleteProject(id: Long) {
        if (projects.remove(id) == null) throw PmException("Проект не найден.")
        history.removeAll { it.kind == HistoryKind.PROJECT && it.entityId == id }
    }

    fun addTeamToProject(projectId: Long, teamId: Long, deadlineAt: Long?, now: Long): ResourceProject {
        val project = project(projectId)
        val team = teams[teamId] ?: throw PmException("Команда не найдена.")
        if (project.estimates.any { it.teamId == teamId }) {
            throw PmException("Эта команда уже добавлена в проект.")
        }
        val estimate = TeamEstimate(
            id = nextEstimateId++,
            projectId = projectId,
            teamId = teamId,
            teamName = team.name,
            status = TeamEstimateStatus.REQUEST_SENT,
            deadlineAt = deadlineAt,
        )
        val updated = ResplanRules.applyDeadlines(
            project.copy(estimates = project.estimates + estimate),
            now,
        )
        projects[projectId] = updated
        addHistory(
            HistoryKind.PROJECT,
            projectId,
            now,
            "Команда «${team.name}»: запрос отправлен.",
        )
        return updated
    }

    fun updateEstimate(
        estimateId: Long,
        status: TeamEstimateStatus,
        deadlineAt: Long?,
        result: EstimateResult?,
        now: Long,
    ): ResourceProject {
        val project = projects.values.firstOrNull { item -> item.estimates.any { it.id == estimateId } }
            ?: throw PmException("Оценка не найдена.")
        val current = project.estimates.first { it.id == estimateId }
        ResplanRules.validateResult(status, result)
        val storedResult = if (status == TeamEstimateStatus.RECEIVED) result else current.result
        val openStatus = if (status == TeamEstimateStatus.OVERDUE) current.previousOpenStatus else status
        val draft = current.copy(
            status = status,
            deadlineAt = deadlineAt,
            result = storedResult,
            previousOpenStatus = if (status.isClosed || status == TeamEstimateStatus.OVERDUE) {
                current.previousOpenStatus
            } else {
                openStatus
            },
        )
        val applied = ResplanRules.applyDeadline(draft, now)
        val updated = project.copy(
            estimates = project.estimates.map { if (it.id == estimateId) applied else it },
        )
        projects[project.id] = updated
        addHistory(
            HistoryKind.PROJECT,
            project.id,
            now,
            "Команда «${applied.teamName}»: ${applied.status.label}.",
        )
        return updated
    }

    fun removeTeamFromProject(estimateId: Long, now: Long): ResourceProject {
        val project = projects.values.firstOrNull { item -> item.estimates.any { it.id == estimateId } }
            ?: throw PmException("Оценка не найдена.")
        val current = project.estimates.first { it.id == estimateId }
        val updated = project.copy(estimates = project.estimates.filterNot { it.id == estimateId })
        projects[project.id] = updated
        addHistory(
            HistoryKind.PROJECT,
            project.id,
            now,
            "Команда «${current.teamName}» убрана из оценки.",
        )
        return updated
    }

    fun addCandidate(
        fullName: String,
        vacancy: String,
        resumeReceivedAt: Long,
        teamLead: String,
        platformUrl: String,
        notes: String,
        now: Long,
    ): Candidate {
        val name = fullName.trim()
        if (name.isEmpty()) throw PmException("Укажите ФИО кандидата.")
        val candidate = Candidate(
            id = nextCandidateId++,
            fullName = name,
            vacancy = vacancy.trim(),
            resumeReceivedAt = resumeReceivedAt,
            teamLead = teamLead.trim(),
            platformUrl = platformUrl.trim(),
            notes = notes.trim(),
            status = HiringStatus.NEW_ON_PLATFORM,
            platformSynced = false,
        )
        candidates[candidate.id] = candidate
        addHistory(
            HistoryKind.CANDIDATE,
            candidate.id,
            now,
            "Добавлен кандидат ${candidate.fullName}. Статус: ${candidate.status.label}.",
        )
        return candidate
    }

    fun updateCandidateProfile(
        id: Long,
        fullName: String,
        vacancy: String,
        resumeReceivedAt: Long,
        teamLead: String,
        platformUrl: String,
        interview1At: Long?,
        interview2At: Long?,
        notes: String,
        now: Long,
    ): Candidate {
        val current = candidate(id)
        val name = fullName.trim()
        if (name.isEmpty()) throw PmException("Укажите ФИО кандидата.")
        val updated = current.copy(
            fullName = name,
            vacancy = vacancy.trim(),
            resumeReceivedAt = resumeReceivedAt,
            teamLead = teamLead.trim(),
            platformUrl = platformUrl.trim(),
            interview1At = interview1At,
            interview2At = interview2At,
            notes = notes.trim(),
        )
        candidates[id] = updated
        addHistory(HistoryKind.CANDIDATE, id, now, "Обновлены данные кандидата.")
        return applyAutomatic(now).let { candidate(id) }
    }

    fun changeCandidateStatus(
        id: Long,
        status: HiringStatus,
        rejectReason: String,
        interview1At: Long?,
        interview2At: Long?,
        platformSynced: Boolean,
        now: Long,
        automatic: Boolean = false,
    ): Candidate {
        val current = candidate(id)
        val nextInterview1 = interview1At ?: current.interview1At
        val nextInterview2 = interview2At ?: current.interview2At
        HiringRules.validateTransition(
            from = current.status,
            to = status,
            rejectReason = rejectReason,
            interview1At = nextInterview1,
            interview2At = nextInterview2,
            automatic = automatic,
        )
        if (!automatic && !platformSynced) {
            throw PmException("Отметьте, что статус обновлён на платформе найма.")
        }
        val updated = current.copy(
            status = status,
            rejectReason = if (status.requiresReason) rejectReason.trim() else current.rejectReason,
            interview1At = nextInterview1,
            interview2At = nextInterview2,
            platformSynced = platformSynced,
        )
        candidates[id] = updated
        val prefix = if (automatic) "Автоматически: " else ""
        addHistory(
            HistoryKind.CANDIDATE,
            id,
            now,
            "${prefix}Статус: ${status.label}.",
            automatic = automatic,
        )
        return updated
    }

    fun markPlatformSynced(id: Long, synced: Boolean, now: Long): Candidate {
        val current = candidate(id)
        val updated = current.copy(platformSynced = synced)
        candidates[id] = updated
        addHistory(
            HistoryKind.CANDIDATE,
            id,
            now,
            if (synced) "Статус отмечен как обновлённый на платформе найма."
            else "Снята отметка обновления на платформе найма.",
        )
        return updated
    }

    fun deleteCandidate(id: Long) {
        if (candidates.remove(id) == null) throw PmException("Кандидат не найден.")
        history.removeAll { it.kind == HistoryKind.CANDIDATE && it.entityId == id }
    }

    fun applyAutomatic(now: Long): Boolean {
        var changed = false
        projects.replaceAll { _, project ->
            val updated = ResplanRules.applyDeadlines(project, now)
            updated.estimates.zip(project.estimates).forEach { (after, before) ->
                if (after.status != before.status) {
                    changed = true
                    addHistory(
                        HistoryKind.PROJECT,
                        project.id,
                        now,
                        "Автоматически: команда «${after.teamName}» — ${after.status.label}.",
                        automatic = true,
                    )
                }
            }
            updated
        }
        candidates.replaceAll { _, candidate ->
            val updated = HiringRules.applyInterviewTime(candidate, now)
            if (updated.status != candidate.status) {
                changed = true
                addHistory(
                    HistoryKind.CANDIDATE,
                    candidate.id,
                    now,
                    "Автоматически: статус «${updated.status.label}».",
                    automatic = true,
                )
            }
            updated
        }
        return changed
    }

    fun bottlenecks(): List<BottleneckItem> {
        val projectItems = projects.values.mapNotNull { project ->
            val reason = ResplanRules.bottleneckReason(project) ?: return@mapNotNull null
            BottleneckItem(
                kind = HistoryKind.PROJECT,
                entityId = project.id,
                title = "${project.number} · ${project.name}",
                subtitle = project.overallStatus.label,
                reason = reason,
            )
        }
        val candidateItems = candidates.values.mapNotNull { candidate ->
            val reason = HiringRules.bottleneckReason(candidate) ?: return@mapNotNull null
            BottleneckItem(
                kind = HistoryKind.CANDIDATE,
                entityId = candidate.id,
                title = candidate.fullName,
                subtitle = candidate.status.label,
                reason = reason,
            )
        }
        return projectItems + candidateItems
    }

    private fun addHistory(
        kind: HistoryKind,
        entityId: Long,
        at: Long,
        message: String,
        automatic: Boolean = false,
    ) {
        history += HistoryEntry(
            id = nextHistoryId++,
            kind = kind,
            entityId = entityId,
            at = at,
            message = message,
            automatic = automatic,
        )
    }
}
