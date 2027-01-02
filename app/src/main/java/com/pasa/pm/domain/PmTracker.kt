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
        snapshot.candidates.forEach { candidate ->
            candidates[candidate.id] = candidate.copy(status = HiringStatus.parse(candidate.status.name))
        }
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
        now: Long,
        comment: String = "",
        deadlineAt: Long? = null,
        teamIds: List<Long> = emptyList(),
        name: String = "",
        source: RequestSource = RequestSource.EMAIL,
        sourceRef: String = "",
    ): ResourceProject {
        val trimmedNumber = number.trim()
        if (trimmedNumber.isEmpty()) throw PmException("Укажите номер проекта.")
        if (projects.values.any { it.number.equals(trimmedNumber, ignoreCase = true) }) {
            throw PmException("Проект с таким номером уже есть.")
        }
        val project = ResourceProject(
            id = nextProjectId++,
            number = trimmedNumber,
            name = name.trim(),
            source = source,
            sourceRef = sourceRef.trim(),
            createdAt = now,
            comment = comment.trim(),
            deadlineAt = deadlineAt,
        )
        projects[project.id] = project
        addHistory(HistoryKind.PROJECT, project.id, now, "Создан проект ${project.number}.")
        teamIds.distinct().forEach { teamId ->
            addTeamToProject(project.id, teamId, deadlineAt, now)
        }
        return project(project.id)
    }

    fun updateProject(
        id: Long,
        number: String,
        comment: String,
        deadlineAt: Long?,
        now: Long,
    ): ResourceProject {
        val current = project(id)
        val trimmedNumber = number.trim()
        if (trimmedNumber.isEmpty()) throw PmException("Укажите номер проекта.")
        if (projects.values.any { it.id != id && it.number.equals(trimmedNumber, ignoreCase = true) }) {
            throw PmException("Проект с таким номером уже есть.")
        }
        val updated = current.copy(
            number = trimmedNumber,
            comment = comment.trim(),
            deadlineAt = deadlineAt,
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
            requestSentAt = now,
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
        val storedResult = EstimateResult(
            hours = result?.hours ?: current.result?.hours,
            sprints = result?.sprints ?: current.result?.sprints,
            people = result?.people ?: current.result?.people,
            comment = (result?.comment ?: current.result?.comment).orEmpty(),
        ).takeUnless { it.isEmpty }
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
            buildString {
                append("Команда «${applied.teamName}»: ${applied.status.label}.")
                val note = applied.result?.comment?.trim().orEmpty()
                if (note.isNotEmpty()) append(" $note")
            },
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
        grade: CandidateGrade,
        addedAt: Long,
        notes: String,
        now: Long,
    ): Candidate {
        val name = fullName.trim()
        if (name.isEmpty()) throw PmException("Укажите ФИО кандидата.")
        val candidate = Candidate(
            id = nextCandidateId++,
            fullName = name,
            resumeReceivedAt = addedAt,
            notes = notes.trim(),
            grade = grade,
            status = HiringStatus.NEW,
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
        grade: CandidateGrade,
        addedAt: Long,
        notes: String,
        interview1At: Long?,
        interview2At: Long?,
        interview1Interviewer: String,
        interview1Team: String,
        interview2Interviewer: String,
        interview2Team: String,
        now: Long,
    ): Candidate {
        val current = candidate(id)
        val name = fullName.trim()
        if (name.isEmpty()) throw PmException("Укажите ФИО кандидата.")
        val updated = current.copy(
            fullName = name,
            grade = grade,
            resumeReceivedAt = addedAt,
            notes = notes.trim(),
            interview1At = interview1At,
            interview2At = interview2At,
            interview1Interviewer = interview1Interviewer.trim(),
            interview1Team = interview1Team.trim(),
            interview2Interviewer = interview2Interviewer.trim(),
            interview2Team = interview2Team.trim(),
            platformSynced = false,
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
        interview1Interviewer: String = "",
        interview1Team: String = "",
        interview2Interviewer: String = "",
        interview2Team: String = "",
        feedback: String = "",
        now: Long,
        automatic: Boolean = false,
    ): Candidate {
        val current = candidate(id)
        val nextInterview1 = interview1At ?: current.interview1At
        val nextInterview2 = interview2At ?: current.interview2At
        val nextInterviewer1 = interview1Interviewer.trim().ifBlank { current.interview1Interviewer }
        val nextTeam1 = interview1Team.trim().ifBlank { current.interview1Team }
        val nextInterviewer2 = interview2Interviewer.trim().ifBlank { current.interview2Interviewer }
        val nextTeam2 = interview2Team.trim().ifBlank { current.interview2Team }
        HiringRules.validateTransition(
            from = current.status,
            to = status,
            rejectReason = rejectReason,
            interview1At = nextInterview1,
            interview2At = nextInterview2,
            interview1Interviewer = nextInterviewer1,
            interview1Team = nextTeam1,
            interview2Interviewer = nextInterviewer2,
            interview2Team = nextTeam2,
            feedback = feedback,
            automatic = automatic,
        )
        val updated = current.copy(
            status = status,
            rejectReason = if (status.requiresReason) rejectReason.trim() else current.rejectReason,
            interview1At = nextInterview1,
            interview2At = nextInterview2,
            interview1Interviewer = nextInterviewer1,
            interview1Team = nextTeam1,
            interview2Interviewer = nextInterviewer2,
            interview2Team = nextTeam2,
            interview1Feedback = if (current.status == HiringStatus.WAITING_FEEDBACK_1 && feedback.isNotBlank()) {
                feedback.trim()
            } else {
                current.interview1Feedback
            },
            interview2Feedback = if (current.status == HiringStatus.WAITING_FEEDBACK_2 && feedback.isNotBlank()) {
                feedback.trim()
            } else {
                current.interview2Feedback
            },
            rejectedAt = if (status == HiringStatus.REJECTED) now else current.rejectedAt,
            platformSynced = false,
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
                title = project.number,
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

    fun urgentResplans(now: Long): List<UrgentItem> = UrgentRules.resplanItems(projects(), now)

    fun urgentHiring(): List<UrgentItem> = UrgentRules.hiringItems(candidates())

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
