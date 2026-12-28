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

enum class HiringStatus(val label: String) {
    NEW_ON_PLATFORM("Новый кандидат на платформе"),
    WAITING_LEADS("Ожидание реакции лидов"),
    WAITING_SLOT("Ожидание слота"),
    INTERVIEW_1_SCHEDULED("Собеседование 1 назначено"),
    WAITING_INTERVIEW_1_FEEDBACK("Ожидание отзыва о собеседовании"),
    TEST_SENT("Тестовое отправлено"),
    TEST_IN_PROGRESS("Тестовое в работе"),
    TEST_REVIEWED("Тестовое проверено"),
    TEST_NOT_REQUIRED("Тестовое не требуется"),
    INTERVIEW_2_SCHEDULED("Собеседование 2 назначено"),
    WAITING_INTERVIEW_2_FEEDBACK("Ожидание отзыва"),
    INTERVIEW_2_RECOMMENDED("Фидбек получен (Рекомендован к найму)"),
    INTERVIEW_2_REJECTED("Фидбек получен (Отказ)"),
    CLUSTER_REVIEW("На согласовании у лидера кластера"),
    CLUSTER_APPROVED("Согласовано"),
    CLUSTER_REJECTED("Отклонено"),
    ONBOARDING("Оформление (1/100) в процессе"),
    DOCUMENTS_SIGNED("Документы подписаны"),
    SECURITY_CHECK("Проверка СБ"),
    SECURITY_PASSED("СБ пройдена"),
    SECURITY_REJECTED("Отказ СБ"),
    HIRED("Принят в штат"),
    CANDIDATE_DECLINED("Кандидат отказался"),
    COMPANY_REJECTED("Отказ компании"),
    ;

    val isTerminal: Boolean
        get() = this == HIRED ||
            this == CANDIDATE_DECLINED ||
            this == COMPANY_REJECTED ||
            this == CLUSTER_REJECTED ||
            this == SECURITY_REJECTED ||
            this == INTERVIEW_2_REJECTED

    val requiresReason: Boolean
        get() = this == CANDIDATE_DECLINED ||
            this == COMPANY_REJECTED ||
            this == CLUSTER_REJECTED ||
            this == SECURITY_REJECTED ||
            this == INTERVIEW_2_REJECTED

    val isWaiting: Boolean
        get() = this == WAITING_LEADS ||
            this == WAITING_SLOT ||
            this == WAITING_INTERVIEW_1_FEEDBACK ||
            this == TEST_SENT ||
            this == TEST_IN_PROGRESS ||
            this == WAITING_INTERVIEW_2_FEEDBACK ||
            this == CLUSTER_REVIEW ||
            this == ONBOARDING ||
            this == SECURITY_CHECK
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
)

data class ResourceProject(
    val id: Long,
    val number: String,
    val name: String,
    val source: RequestSource,
    val sourceRef: String,
    val createdAt: Long,
    val estimates: List<TeamEstimate> = emptyList(),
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
    val vacancy: String,
    val resumeReceivedAt: Long,
    val teamLead: String,
    val platformUrl: String,
    val interview1At: Long? = null,
    val interview2At: Long? = null,
    val status: HiringStatus = HiringStatus.NEW_ON_PLATFORM,
    val rejectReason: String = "",
    val platformSynced: Boolean = false,
    val notes: String = "",
) {
    val isBottleneck: Boolean
        get() = HiringRules.isBottleneck(this)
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

class PmException(message: String) : IllegalArgumentException(message)

internal fun formatNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
