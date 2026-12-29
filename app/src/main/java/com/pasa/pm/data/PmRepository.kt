package com.pasa.pm.data

import com.pasa.pm.domain.Candidate
import com.pasa.pm.domain.CandidateGrade
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.HistoryEntry
import com.pasa.pm.domain.HistoryKind
import com.pasa.pm.domain.PmException
import com.pasa.pm.domain.PmTracker
import com.pasa.pm.domain.RequestSource
import com.pasa.pm.domain.ResourceProject
import com.pasa.pm.domain.Team
import com.pasa.pm.domain.TeamEstimate
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerBackup
import com.pasa.pm.domain.TrackerSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PmRepository(
    private val dao: PmDao,
    private val autoBackup: AutoBackupStore,
    private val checkpoint: () -> Unit = {},
) {
    private val mutex = Mutex()
    private val tracker = PmTracker()
    private var loaded = false
    var recoveredFromAutoBackup: Boolean = false
        private set

    suspend fun load() = mutex.withLock {
        if (loaded) return
        recoveredFromAutoBackup = false
        withContext(Dispatchers.IO) {
            val disk = readDisk()
            when (disk) {
                DiskRead.Failed -> {
                    val recovered = autoBackup.readLatest()
                        ?: throw PmException("Не удалось прочитать сохранённые данные.")
                    tracker.restore(recovered)
                    recoveredFromAutoBackup = true
                }
                DiskRead.Empty -> {
                    val recovered = autoBackup.readLatest()
                    if (recovered != null && TrackerBackup.hasUserData(recovered)) {
                        tracker.restore(recovered)
                        recoveredFromAutoBackup = true
                    } else {
                        tracker.seedDefaultTeams()
                    }
                }
                is DiskRead.Ready -> tracker.restore(disk.snapshot)
            }
        }
        persistLocked()
        loaded = true
    }

    suspend fun snapshot(): TrackerSnapshot = mutex.withLock { tracker.snapshot() }

    suspend fun exportBackup(): String = mutex.withLock {
        ensureLoaded()
        checkpointQuietly()
        TrackerBackup.encode(tracker.snapshot())
    }

    suspend fun restoreBackup(text: String): TrackerSnapshot = mutex.withLock {
        ensureLoaded()
        val decoded = try {
            TrackerBackup.decode(text)
        } catch (error: Exception) {
            throw if (error is PmException) error else PmException("Файл копии повреждён.")
        }
        val previous = tracker.snapshot()
        try {
            tracker.restore(decoded)
            persistLocked()
        } catch (error: Exception) {
            tracker.restore(previous)
            persistLocked()
            throw PmException("Восстановление оборвалось, текущие данные оставлены.")
        }
        tracker.snapshot()
    }

    suspend fun applyAutomatic(now: Long): TrackerSnapshot = mutate {
        tracker.applyAutomatic(now)
    }

    suspend fun addTeam(name: String): TrackerSnapshot = mutate { tracker.addTeam(name) }

    suspend fun renameTeam(id: Long, name: String): TrackerSnapshot = mutate { tracker.renameTeam(id, name) }

    suspend fun deleteTeam(id: Long): TrackerSnapshot = mutate { tracker.deleteTeam(id) }

    suspend fun addProject(
        number: String,
        comment: String,
        deadlineAt: Long?,
        teamIds: List<Long>,
        now: Long,
    ): TrackerSnapshot = mutate {
        tracker.addProject(
            number = number,
            now = now,
            comment = comment,
            deadlineAt = deadlineAt,
            teamIds = teamIds,
        )
    }

    suspend fun updateProject(
        id: Long,
        number: String,
        comment: String,
        deadlineAt: Long?,
        now: Long,
    ): TrackerSnapshot = mutate { tracker.updateProject(id, number, comment, deadlineAt, now) }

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
        grade: CandidateGrade,
        addedAt: Long,
        notes: String,
        now: Long,
    ): TrackerSnapshot = mutate {
        tracker.addCandidate(fullName, grade, addedAt, notes, now)
    }

    suspend fun updateCandidateProfile(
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
    ): TrackerSnapshot = mutate {
        tracker.updateCandidateProfile(
            id,
            fullName,
            grade,
            addedAt,
            notes,
            interview1At,
            interview2At,
            interview1Interviewer,
            interview1Team,
            interview2Interviewer,
            interview2Team,
            now,
        )
    }

    suspend fun changeCandidateStatus(
        id: Long,
        status: HiringStatus,
        rejectReason: String,
        interview1At: Long?,
        interview2At: Long?,
        interview1Interviewer: String,
        interview1Team: String,
        interview2Interviewer: String,
        interview2Team: String,
        feedback: String,
        now: Long,
    ): TrackerSnapshot = mutate {
        tracker.changeCandidateStatus(
            id = id,
            status = status,
            rejectReason = rejectReason,
            interview1At = interview1At,
            interview2At = interview2At,
            interview1Interviewer = interview1Interviewer,
            interview1Team = interview1Team,
            interview2Interviewer = interview2Interviewer,
            interview2Team = interview2Team,
            feedback = feedback,
            now = now,
        )
    }

    suspend fun markPlatformSynced(id: Long, synced: Boolean, now: Long): TrackerSnapshot =
        mutate { tracker.markPlatformSynced(id, synced, now) }

    suspend fun deleteCandidate(id: Long): TrackerSnapshot = mutate { tracker.deleteCandidate(id) }

    private suspend fun mutate(block: () -> Unit): TrackerSnapshot = mutex.withLock {
        ensureLoaded()
        block()
        persistLocked()
        tracker.snapshot()
    }

    private fun ensureLoaded() {
        if (!loaded) throw PmException("Данные ещё не загружены.")
    }

    private suspend fun persistLocked() {
        val snapshot = tracker.snapshot()
        withContext(Dispatchers.IO) {
            dao.replaceAll(
                teams = snapshot.teams.map { TeamEntity(it.id, it.name) },
                projects = snapshot.projects.map {
                    ProjectEntity(
                        id = it.id,
                        number = it.number,
                        name = it.name,
                        source = it.source.name,
                        sourceRef = it.sourceRef,
                        createdAt = it.createdAt,
                        comment = it.comment,
                        deadlineAt = it.deadlineAt,
                    )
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
                            requestSentAt = estimate.requestSentAt,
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
                        grade = it.grade.name,
                        interview1Interviewer = it.interview1Interviewer,
                        interview1Team = it.interview1Team,
                        interview2Interviewer = it.interview2Interviewer,
                        interview2Team = it.interview2Team,
                        interview1Feedback = it.interview1Feedback,
                        interview2Feedback = it.interview2Feedback,
                        rejectedAt = it.rejectedAt,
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
                    MetaEntity("schema", "3"),
                ),
            )
            runCatching { autoBackup.write(snapshot) }
            checkpointQuietly()
        }
    }

    private suspend fun readDisk(): DiskRead {
        return try {
            val counts = listOf(
                dao.teamCount(),
                dao.projectCount(),
                dao.estimateCount(),
                dao.candidateCount(),
                dao.historyCount(),
                dao.metaCount(),
            )
            if (counts.all { it == 0 }) {
                DiskRead.Empty
            } else {
                DiskRead.Ready(readSnapshot())
            }
        } catch (_: Exception) {
            DiskRead.Failed
        }
    }

    private suspend fun readSnapshot(): TrackerSnapshot {
        val teams = dao.teams()
        val projects = dao.projects()
        val estimates = dao.estimates()
        val candidates = dao.candidates()
        val history = dao.history()
        val meta = dao.meta().associate { it.key to it.value }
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
                    comment = project.comment,
                    deadlineAt = project.deadlineAt,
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
                            requestSentAt = estimate.requestSentAt,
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
                    status = HiringStatus.parse(it.status),
                    rejectReason = it.rejectReason,
                    platformSynced = it.platformSynced,
                    notes = it.notes,
                    grade = CandidateGrade.parse(it.grade),
                    interview1Interviewer = it.interview1Interviewer,
                    interview1Team = it.interview1Team,
                    interview2Interviewer = it.interview2Interviewer,
                    interview2Team = it.interview2Team,
                    interview1Feedback = it.interview1Feedback,
                    interview2Feedback = it.interview2Feedback,
                    rejectedAt = it.rejectedAt,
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

    private fun checkpointQuietly() {
        runCatching { checkpoint() }
    }

    private sealed class DiskRead {
        data object Empty : DiskRead()
        data object Failed : DiskRead()
        data class Ready(val snapshot: TrackerSnapshot) : DiskRead()
    }
}
