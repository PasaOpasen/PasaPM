package com.pasa.pm.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val id: Long,
    val name: String,
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: Long,
    val number: String,
    val name: String,
    val source: String,
    val sourceRef: String,
    val createdAt: Long,
)

@Entity(tableName = "estimates")
data class EstimateEntity(
    @PrimaryKey val id: Long,
    val projectId: Long,
    val teamId: Long,
    val teamName: String,
    val status: String,
    val deadlineAt: Long?,
    val hours: Double?,
    val sprints: Double?,
    val people: Double?,
    val comment: String,
    val previousOpenStatus: String,
)

@Entity(tableName = "candidates")
data class CandidateEntity(
    @PrimaryKey val id: Long,
    val fullName: String,
    val vacancy: String,
    val resumeReceivedAt: Long,
    val teamLead: String,
    val platformUrl: String,
    val interview1At: Long?,
    val interview2At: Long?,
    val status: String,
    val rejectReason: String,
    val platformSynced: Boolean,
    val notes: String,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: Long,
    val kind: String,
    val entityId: Long,
    val at: Long,
    val message: String,
    val automatic: Boolean,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
