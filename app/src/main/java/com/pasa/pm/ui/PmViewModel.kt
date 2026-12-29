package com.pasa.pm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pasa.pm.data.PmRepository
import com.pasa.pm.domain.CandidateGrade
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.PmException
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PmUiState(
    val loading: Boolean = true,
    val snapshot: TrackerSnapshot? = null,
    val message: String? = null,
    val recoveredFromAutoBackup: Boolean = false,
)

class PmViewModel(
    private val repository: PmRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PmUiState())
    val state: StateFlow<PmUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                repository.load()
                repository.applyAutomatic(System.currentTimeMillis())
            }.onSuccess { snapshot ->
                _state.value = PmUiState(
                    loading = false,
                    snapshot = snapshot,
                    recoveredFromAutoBackup = repository.recoveredFromAutoBackup,
                    message = if (repository.recoveredFromAutoBackup) {
                        "База не прочиталась, данные подняты из внутренней копии."
                    } else {
                        null
                    },
                )
            }.onFailure { error ->
                _state.value = PmUiState(loading = false, message = error.message)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                tickAutomatic()
            }
        }
    }

    fun consumeMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun tickAutomatic() {
        runAction { repository.applyAutomatic(System.currentTimeMillis()) }
    }

    fun addTeam(name: String) = runAction { repository.addTeam(name) }

    fun renameTeam(id: Long, name: String) = runAction { repository.renameTeam(id, name) }

    fun deleteTeam(id: Long) = runAction { repository.deleteTeam(id) }

    fun addProject(number: String, comment: String, deadlineAt: Long?, teamIds: List<Long>) =
        runAction { repository.addProject(number, comment, deadlineAt, teamIds, now()) }

    fun updateProject(id: Long, number: String, comment: String, deadlineAt: Long?) =
        runAction { repository.updateProject(id, number, comment, deadlineAt, now()) }

    fun deleteProject(id: Long) = runAction { repository.deleteProject(id) }

    fun addTeamToProject(projectId: Long, teamId: Long, deadlineAt: Long?) =
        runAction { repository.addTeamToProject(projectId, teamId, deadlineAt, now()) }

    fun updateEstimate(
        estimateId: Long,
        status: TeamEstimateStatus,
        deadlineAt: Long?,
        result: EstimateResult?,
    ) = runAction { repository.updateEstimate(estimateId, status, deadlineAt, result, now()) }

    fun removeTeamFromProject(estimateId: Long) =
        runAction { repository.removeTeamFromProject(estimateId, now()) }

    fun addCandidate(
        fullName: String,
        grade: CandidateGrade,
        addedAt: Long,
        notes: String,
    ) = runAction {
        repository.addCandidate(fullName, grade, addedAt, notes, now())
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
    ) = runAction {
        repository.updateCandidateProfile(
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
            now(),
        )
    }

    fun changeCandidateStatus(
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
    ) = runAction {
        repository.changeCandidateStatus(
            id,
            status,
            rejectReason,
            interview1At,
            interview2At,
            interview1Interviewer,
            interview1Team,
            interview2Interviewer,
            interview2Team,
            feedback,
            now(),
        )
    }

    fun markPlatformSynced(id: Long, synced: Boolean) =
        runAction { repository.markPlatformSynced(id, synced, now()) }

    fun deleteCandidate(id: Long) = runAction { repository.deleteCandidate(id) }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.exportBackup() }
                .onSuccess(onReady)
                .onFailure { error ->
                    _state.value = _state.value.copy(message = error.message ?: "Не удалось сохранить копию.")
                }
        }
    }

    fun restoreBackup(text: String) = runAction { repository.restoreBackup(text) }

    private fun now(): Long = System.currentTimeMillis()

    private fun runAction(block: suspend () -> TrackerSnapshot) {
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { snapshot ->
                    _state.value = _state.value.copy(loading = false, snapshot = snapshot, message = null)
                }
                .onFailure { error ->
                    val text = if (error is PmException) error.message else error.message
                    _state.value = _state.value.copy(message = text ?: "Не удалось сохранить изменение.")
                }
        }
    }

    class Factory(private val repository: PmRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PmViewModel(repository) as T
        }
    }
}
