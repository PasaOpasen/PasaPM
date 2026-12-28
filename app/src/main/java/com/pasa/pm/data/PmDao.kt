package com.pasa.pm.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface PmDao {
    @Query("SELECT * FROM teams")
    suspend fun teams(): List<TeamEntity>

    @Query("SELECT * FROM projects")
    suspend fun projects(): List<ProjectEntity>

    @Query("SELECT * FROM estimates")
    suspend fun estimates(): List<EstimateEntity>

    @Query("SELECT * FROM candidates")
    suspend fun candidates(): List<CandidateEntity>

    @Query("SELECT * FROM history")
    suspend fun history(): List<HistoryEntity>

    @Query("SELECT * FROM meta")
    suspend fun meta(): List<MetaEntity>

    @Query("SELECT COUNT(*) FROM teams")
    suspend fun teamCount(): Int

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun projectCount(): Int

    @Query("SELECT COUNT(*) FROM estimates")
    suspend fun estimateCount(): Int

    @Query("SELECT COUNT(*) FROM candidates")
    suspend fun candidateCount(): Int

    @Query("SELECT COUNT(*) FROM history")
    suspend fun historyCount(): Int

    @Query("SELECT COUNT(*) FROM meta")
    suspend fun metaCount(): Int

    @Query("DELETE FROM teams")
    suspend fun clearTeams()

    @Query("DELETE FROM projects")
    suspend fun clearProjects()

    @Query("DELETE FROM estimates")
    suspend fun clearEstimates()

    @Query("DELETE FROM candidates")
    suspend fun clearCandidates()

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    @Query("DELETE FROM meta")
    suspend fun clearMeta()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeams(items: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjects(items: List<ProjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEstimates(items: List<EstimateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCandidates(items: List<CandidateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(items: List<HistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(items: List<MetaEntity>)

    @Transaction
    suspend fun replaceAll(
        teams: List<TeamEntity>,
        projects: List<ProjectEntity>,
        estimates: List<EstimateEntity>,
        candidates: List<CandidateEntity>,
        history: List<HistoryEntity>,
        meta: List<MetaEntity>,
    ) {
        clearTeams()
        clearProjects()
        clearEstimates()
        clearCandidates()
        clearHistory()
        clearMeta()
        insertTeams(teams)
        insertProjects(projects)
        insertEstimates(estimates)
        insertCandidates(candidates)
        insertHistory(history)
        insertMeta(meta)
    }
}
