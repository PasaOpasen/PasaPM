package com.pasa.pm.data

import com.pasa.pm.domain.Candidate
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.HistoryEntry
import com.pasa.pm.domain.HistoryKind
import com.pasa.pm.domain.PmTracker
import com.pasa.pm.domain.RequestSource
import com.pasa.pm.domain.ResourceProject
import com.pasa.pm.domain.Team
import com.pasa.pm.domain.TeamEstimate
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PmRepository(
    private val dao: PmDao,
) {
    private val mutex = Mutex()
    private val tracker = PmTracker()
    private var loaded = false

    suspend fun load() = mutex.withLock {
        if (loaded) return
        withContext(Dispatchers.IO) {
            val snapshot = readSnapshot()
            if (snapshot != null) {
                tracker.restore(snapshot)
            } else {
                tracker.seedDefaultTeams()
            }
        }
        persistLocked()
        loaded = true
    }

    suspend fun snapshot(): TrackerSnapshot = mutex.withLock { tracker.snapshot() }

    suspend fun applyAutomatic(now: Long): TrackerSnapshot = mutate {
        tracker.applyAutomatic(now)
    }

    suspend fun addTeam(name: String): TrackerSnapshot = mutate { tracker.addTeam(name) }

    suspend fun renameTeam(id: Long, name: String): TrackerSnapshot = mutate { tracker.renameTeam(id, name) }

    suspend fun deleteTeam(id: Long): TrackerSnapshot = mutate { tracker.deleteTeam(id) }

    suspend fun addProject(
        number: String,
        name: String,
        source: RequestSource,
        sourceRef: String,
        now: Long,
    ): TrackerSnapshot = mutate { tracker.addProject(number, name, source, sourceRef, now) }

    suspend fun updateProject(
        id: Long,
        number: String,
        name: String,
        source: RequestSource,
        sourceRef: String,
        now: Long,
    ): TrackerSnapshot = mutate { tracker.updateProject(id, number, name, source, sourceRef, now) }

    suspend fun deleteProject(id: Long): TrackerSnapshot = mutate { tracker.deleteProject(id) }

    suspend fun addTeamToProject(
        projectId: Long,
        teamId: Long,
        deadlineAt: Long?,
        now: Long,
    ): TrackerSnapshot = mutate { tracker.addTeamToProject(projectId, teamId, deadlineAt, now) }

    suspend fun updateEstimate(
        estimateId: Long,
        status: TeamEstimateStatus,
        deadlineAt: Long?,
        result: EstimateResult?,
        now: Long,
    ): TrackerSnapshot = mutate { tracker.updateEstimate(estimateId, status, deadlineAt, result, now) }

    suspend fun removeTeamFromProject(estimateId: Long, now: Long): TrackerSnapshot =
        mutate { tracker.removeTeamFromProject(estimateId, now) }

    suspend fun addCandidate(
        fullName: String,
        vacancy: String,
        resumeReceivedAt: Long,
        teamLead: String,
        platformUrl: String,
        notes: String,
        now: Long,
    ): TrackerSnapshot = mutate {
        tracker.addCandidate(fullName, vacancy, resumeReceivedAt, teamLead, platformUrl, notes, now)
    }

    suspend fun updateCandidateProfile(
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
    ): TrackerSnapshot = mutate {
        tracker.updateCandidateProfile(
            id,
            fullName,
            vacancy,
            resumeReceivedAt,
            teamLead,
            platformUrl,
            interview1At,
            interview2At,
            notes,
            now,
        )
    }

    suspend fun changeCandidateStatus(
        id: Long,
        status: HiringStatus,
        rejectReason: String,
        interview1At: Long?,
        interview2At: Long?,
        platformSynced: Boolean,
        now: Long,
    ): TrackerSnapshot = mutate {
        tracker.changeCandidateStatus(
            id,
            status,
            rejectReason,
            interview1At,
            interview2At,
            platformSynced,
            now,
        )
    }

    suspend fun markPlatformSynced(id: Long, synced: Boolean, now: Long): TrackerSnapshot =
        mutate { tracker.markPlatformSynced(id, synced, now) }

    suspend fun deleteCandidate(id: Long): TrackerSnapshot = mutate { tracker.deleteCandidate(id) }

    private suspend fun mutate(block: () -> Unit): TrackerSnapshot = mutex.withLock {
        block()
        persistLocked()
        tracker.snapshot()
    }

    private suspend fun persistLocked() {
        val snapshot = tracker.snapshot()
        withContext(Dispatchers.IO) {
            dao.replaceAll(
                teams = snapshot.teams.map { TeamEntity(it.id, it.name) },
                projects = snapshot.projects.map {
                    ProjectEntity(it.id, it.number, it.name, it.source.name, it.sourceRef, it.createdAt)
                },
                estimates = snapshot.projects.flatMap { project ->
                    project.estimates.map { estimate ->
                        EstimateEntity(
                            id = estimate.id,
                            projectId = estimate.projectId,
                            teamId = estimate.teamId,
                            teamName = estimate.teamName,
                            status = estimate.status.name,
                            deadlineAt = estimate.deadlineAt,
                            hours = estimate.result?.hours,
                            sprints = estimate.result?.sprints,
                            people = estimate.result?.people,
                            comment = estimate.result?.comment.orEmpty(),
                            previousOpenStatus = estimate.previousOpenStatus.name,
                        )
                    }
                },
                candidates = snapshot.candidates.map {
                    CandidateEntity(
                        id = it.id,
                        fullName = it.fullName,
                        vacancy = it.vacancy,
                        resumeReceivedAt = it.resumeReceivedAt,
                        teamLead = it.teamLead,
                        platformUrl = it.platformUrl,
                        interview1At = it.interview1At,
                        interview2At = it.interview2At,
                        status = it.status.name,
                        rejectReason = it.rejectReason,
                        platformSynced = it.platformSynced,
                        notes = it.notes,
                    )
                },
                history = snapshot.history.map {
                    HistoryEntity(it.id, it.kind.name, it.entityId, it.at, it.message, it.automatic)
                },
                meta = listOf(
                    MetaEntity("nextTeamId", snapshot.nextTeamId.toString()),
                    MetaEntity("nextProjectId", snapshot.nextProjectId.toString()),
                    MetaEntity("nextEstimateId", snapshot.nextEstimateId.toString()),
                    MetaEntity("nextCandidateId", snapshot.nextCandidateId.toString()),
                    MetaEntity("nextHistoryId", snapshot.nextHistoryId.toString()),
                ),
            )
        }
    }

    private suspend fun readSnapshot(): TrackerSnapshot? {
        val teams = dao.teams()
        val projects = dao.projects()
        val estimates = dao.estimates()
        val candidates = dao.candidates()
        val history = dao.history()
        val meta = dao.meta().associate { it.key to it.value }
        if (teams.isEmpty() && projects.isEmpty() && candidates.isEmpty() && meta.isEmpty()) {
            return null
        }
        val estimatesByProject = estimates.groupBy { it.projectId }
        return TrackerSnapshot(
            teams = teams.map { Team(it.id, it.name) },
            projects = projects.map { project ->
                ResourceProject(
                    id = project.id,
                    number = project.number,
                    name = project.name,
                    source = RequestSource.valueOf(project.source),
                    sourceRef = project.sourceRef,
                    createdAt = project.createdAt,
                    estimates = estimatesByProject[project.id].orEmpty().map { estimate ->
                        TeamEstimate(
                            id = estimate.id,
                            projectId = estimate.projectId,
                            teamId = estimate.teamId,
                            teamName = estimate.teamName,
                            status = TeamEstimateStatus.valueOf(estimate.status),
                            deadlineAt = estimate.deadlineAt,
                            result = EstimateResult(
                                hours = estimate.hours,
                                sprints = estimate.sprints,
                                people = estimate.people,
                                comment = estimate.comment,
                            ).takeUnless { it.isEmpty },
                            previousOpenStatus = TeamEstimateStatus.valueOf(estimate.previousOpenStatus),
                        )
                    },
                )
            },
            candidates = candidates.map {
                Candidate(
                    id = it.id,
                    fullName = it.fullName,
                    vacancy = it.vacancy,
                    resumeReceivedAt = it.resumeReceivedAt,
                    teamLead = it.teamLead,
                    platformUrl = it.platformUrl,
                    interview1At = it.interview1At,
                    interview2At = it.interview2At,
                    status = HiringStatus.valueOf(it.status),
                    rejectReason = it.rejectReason,
                    platformSynced = it.platformSynced,
                    notes = it.notes,
                )
            },
            history = history.map {
                HistoryEntry(
                    id = it.id,
                    kind = HistoryKind.valueOf(it.kind),
                    entityId = it.entityId,
                    at = it.at,
                    message = it.message,
                    automatic = it.automatic,
                )
            },
            nextTeamId = meta["nextTeamId"]?.toLongOrNull() ?: ((teams.maxOfOrNull { it.id } ?: 0L) + 1),
            nextProjectId = meta["nextProjectId"]?.toLongOrNull() ?: ((projects.maxOfOrNull { it.id } ?: 0L) + 1),
            nextEstimateId = meta["nextEstimateId"]?.toLongOrNull() ?: ((estimates.maxOfOrNull { it.id } ?: 0L) + 1),
            nextCandidateId = meta["nextCandidateId"]?.toLongOrNull() ?: ((candidates.maxOfOrNull { it.id } ?: 0L) + 1),
            nextHistoryId = meta["nextHistoryId"]?.toLongOrNull() ?: ((history.maxOfOrNull { it.id } ?: 0L) + 1),
        )
    }
}
