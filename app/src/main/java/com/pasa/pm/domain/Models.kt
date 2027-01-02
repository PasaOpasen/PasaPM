package com.pasa.pm.domain

enum class RequestSource(val label: String) {
    EMAIL("Письмо"),
    EXCEL("Excel-выгрузка"),
}

enum class TeamEstimateStatus(val label: String) {
    REQUEST_SENT("Запрос отправлен"),
    IN_PROGRESS("В процессе оценки"),
    RECEIVED("Оценка получена"),
    NOT_NEEDED("Ресурсы не требуются"),
    OVERDUE("Просрочено"),
    ;

    val isClosed: Boolean
        get() = this == RECEIVED || this == NOT_NEEDED
}

enum class ProjectEstimateStatus(val label: String) {
    NO_TEAMS("Нет команд"),
    WAITING_ALL("Ждём все команды"),
    PARTIAL("Частично получено"),
    COMPLETE("Оценка завершена"),
}

enum class CandidateGrade(val label: String) {
    JUNIOR("Junior"),
    MIDDLE("Middle"),
    SENIOR("Senior"),
    ;

    companion object {
        fun parse(name: String?): CandidateGrade {
            if (name.isNullOrBlank()) return MIDDLE
            return entries.firstOrNull { it.name == name || it.label.equals(name, ignoreCase = true) } ?: MIDDLE
        }
    }
}

enum class HiringStatus(val label: String) {
    NEW("Новый"),
    INTERVIEW_1("Собеседование 1"),
    WAITING_FEEDBACK_1("Ожидание отзыва о собеседовании"),
    TEST("Тестовое задание"),
    WAITING_TEST("Ожидание тестового"),
    INTERVIEW_2("Собеседование 2"),
    WAITING_FEEDBACK_2("Ожидание отзыва о собеседовании"),
    APPROVAL("Согласование у лидера кластера"),
    ONBOARDING("Оформление"),
    ONBOARDING_FORM("Оформление на 1/100"),
    HIRED("Принят"),
    REJECTED("Отказ"),
    ;

    val isTerminal: Boolean
        get() = this == HIRED || this == REJECTED

    val isRejected: Boolean
        get() = this == REJECTED

    val requiresReason: Boolean
        get() = this == REJECTED

    val isWaiting: Boolean
        get() = this == WAITING_FEEDBACK_1 ||
            this == WAITING_TEST ||
            this == WAITING_FEEDBACK_2 ||
            this == APPROVAL ||
            this == ONBOARDING ||
            this == ONBOARDING_FORM

    val needsInterviewFeedback: Boolean
        get() = this == WAITING_FEEDBACK_1 || this == WAITING_FEEDBACK_2

    companion object {
        fun parse(name: String): HiringStatus {
            entries.firstOrNull { it.name == name }?.let { return it }
            return when (name) {
                "NEW_ON_PLATFORM", "WAITING_LEADS", "WAITING_SLOT" -> NEW
                "INTERVIEW_1_SCHEDULED" -> INTERVIEW_1
                "WAITING_INTERVIEW_1_FEEDBACK" -> WAITING_FEEDBACK_1
                "TEST_SENT" -> TEST
                "TEST_IN_PROGRESS", "TEST_REVIEWED", "TEST_NOT_REQUIRED" -> WAITING_TEST
                "INTERVIEW_2_SCHEDULED" -> INTERVIEW_2
                "WAITING_INTERVIEW_2_FEEDBACK", "INTERVIEW_2_RECOMMENDED" -> WAITING_FEEDBACK_2
                "INTERVIEW_2_REJECTED", "CLUSTER_REJECTED", "SECURITY_REJECTED",
                "CANDIDATE_DECLINED", "COMPANY_REJECTED",
                -> REJECTED
                "CLUSTER_REVIEW", "CLUSTER_APPROVED" -> APPROVAL
                "DOCUMENTS_SIGNED", "SECURITY_CHECK", "SECURITY_PASSED" -> ONBOARDING_FORM
                else -> throw PmException("Неизвестный статус кандидата «$name».")
            }
        }
    }
}

enum class HistoryKind {
    PROJECT,
    CANDIDATE,
}

data class Team(
    val id: Long,
    val name: String,
)

data class EstimateResult(
    val hours: Double? = null,
    val sprints: Double? = null,
    val people: Double? = null,
    val comment: String = "",
) {
    val isEmpty: Boolean
        get() = hours == null && sprints == null && people == null && comment.isBlank()

    fun summary(): String {
        val parts = buildList {
            hours?.let { add("${formatNumber(it)} ч") }
            sprints?.let { add("${formatNumber(it)} спр.") }
            people?.let { add("${formatNumber(it)} чел.") }
            if (comment.isNotBlank()) add(comment)
        }
        return parts.joinToString(", ")
    }
}

data class TeamEstimate(
    val id: Long,
    val projectId: Long,
    val teamId: Long,
    val teamName: String,
    val status: TeamEstimateStatus,
    val deadlineAt: Long? = null,
    val result: EstimateResult? = null,
    val previousOpenStatus: TeamEstimateStatus = TeamEstimateStatus.REQUEST_SENT,
    val requestSentAt: Long? = null,
)

data class ResourceProject(
    val id: Long,
    val number: String,
    val name: String = "",
    val source: RequestSource = RequestSource.EMAIL,
    val sourceRef: String = "",
    val createdAt: Long,
    val estimates: List<TeamEstimate> = emptyList(),
    val comment: String = "",
    val deadlineAt: Long? = null,
) {
    val overallStatus: ProjectEstimateStatus
        get() = ResplanRules.overallStatus(estimates)

    val hasOverdue: Boolean
        get() = estimates.any { it.status == TeamEstimateStatus.OVERDUE }

    val isBottleneck: Boolean
        get() = hasOverdue || estimates.any { !it.status.isClosed }
}

data class Candidate(
    val id: Long,
    val fullName: String,
    val vacancy: String = "",
    val resumeReceivedAt: Long,
    val teamLead: String = "",
    val platformUrl: String = "",
    val interview1At: Long? = null,
    val interview2At: Long? = null,
    val status: HiringStatus = HiringStatus.NEW,
    val rejectReason: String = "",
    val platformSynced: Boolean = false,
    val notes: String = "",
    val grade: CandidateGrade = CandidateGrade.MIDDLE,
    val interview1Interviewer: String = "",
    val interview1Team: String = "",
    val interview2Interviewer: String = "",
    val interview2Team: String = "",
    val interview1Feedback: String = "",
    val interview2Feedback: String = "",
    val rejectedAt: Long? = null,
) {
    val isBottleneck: Boolean
        get() = HiringRules.isBottleneck(this)

    val needsPlatformUpdate: Boolean
        get() = !platformSynced
}

data class HistoryEntry(
    val id: Long,
    val kind: HistoryKind,
    val entityId: Long,
    val at: Long,
    val message: String,
    val automatic: Boolean = false,
)

data class NextAction(
    val title: String,
    val detail: String,
)

data class BottleneckItem(
    val kind: HistoryKind,
    val entityId: Long,
    val title: String,
    val subtitle: String,
    val reason: String,
)

enum class UrgentKind {
    OVERDUE,
    REMINDER,
    FEEDBACK,
    PLATFORM,
    WAITING,
}

data class UrgentItem(
    val kind: HistoryKind,
    val entityId: Long,
    val title: String,
    val subtitle: String,
    val reason: String,
    val urgentKind: UrgentKind,
)

class PmException(message: String) : IllegalArgumentException(message)

internal fun formatNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
