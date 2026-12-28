package com.pasa.pm.domain

object HiringRules {
    fun allowedNext(status: HiringStatus): List<HiringStatus> {
        val commonReject = listOf(HiringStatus.CANDIDATE_DECLINED, HiringStatus.COMPANY_REJECTED)
        val next = when (status) {
            HiringStatus.NEW_ON_PLATFORM -> listOf(HiringStatus.WAITING_LEADS)
            HiringStatus.WAITING_LEADS -> listOf(HiringStatus.WAITING_SLOT)
            HiringStatus.WAITING_SLOT -> listOf(HiringStatus.INTERVIEW_1_SCHEDULED)
            HiringStatus.INTERVIEW_1_SCHEDULED -> listOf(HiringStatus.WAITING_INTERVIEW_1_FEEDBACK)
            HiringStatus.WAITING_INTERVIEW_1_FEEDBACK -> listOf(
                HiringStatus.TEST_SENT,
                HiringStatus.TEST_NOT_REQUIRED,
            )
            HiringStatus.TEST_SENT -> listOf(HiringStatus.TEST_IN_PROGRESS)
            HiringStatus.TEST_IN_PROGRESS -> listOf(HiringStatus.TEST_REVIEWED)
            HiringStatus.TEST_REVIEWED,
            HiringStatus.TEST_NOT_REQUIRED,
            -> listOf(
                HiringStatus.INTERVIEW_2_SCHEDULED,
                HiringStatus.CLUSTER_REVIEW,
            )
            HiringStatus.INTERVIEW_2_SCHEDULED -> listOf(HiringStatus.WAITING_INTERVIEW_2_FEEDBACK)
            HiringStatus.WAITING_INTERVIEW_2_FEEDBACK -> listOf(
                HiringStatus.INTERVIEW_2_RECOMMENDED,
                HiringStatus.INTERVIEW_2_REJECTED,
            )
            HiringStatus.INTERVIEW_2_RECOMMENDED -> listOf(HiringStatus.CLUSTER_REVIEW)
            HiringStatus.CLUSTER_REVIEW -> listOf(
                HiringStatus.CLUSTER_APPROVED,
                HiringStatus.CLUSTER_REJECTED,
            )
            HiringStatus.CLUSTER_APPROVED -> listOf(HiringStatus.ONBOARDING)
            HiringStatus.ONBOARDING -> listOf(HiringStatus.DOCUMENTS_SIGNED)
            HiringStatus.DOCUMENTS_SIGNED -> listOf(HiringStatus.SECURITY_CHECK)
            HiringStatus.SECURITY_CHECK -> listOf(
                HiringStatus.SECURITY_PASSED,
                HiringStatus.SECURITY_REJECTED,
            )
            HiringStatus.SECURITY_PASSED -> listOf(HiringStatus.HIRED)
            HiringStatus.INTERVIEW_2_REJECTED,
            HiringStatus.CLUSTER_REJECTED,
            HiringStatus.SECURITY_REJECTED,
            HiringStatus.HIRED,
            HiringStatus.CANDIDATE_DECLINED,
            HiringStatus.COMPANY_REJECTED,
            -> emptyList()
        }
        return if (status.isTerminal) next else next + commonReject
    }

    fun applyInterviewTime(candidate: Candidate, now: Long): Candidate {
        if (candidate.status == HiringStatus.INTERVIEW_1_SCHEDULED) {
            val at = candidate.interview1At ?: return candidate
            if (now >= at) {
                return candidate.copy(
                    status = HiringStatus.WAITING_INTERVIEW_1_FEEDBACK,
                    platformSynced = false,
                )
            }
        }
        if (candidate.status == HiringStatus.INTERVIEW_2_SCHEDULED) {
            val at = candidate.interview2At ?: return candidate
            if (now >= at) {
                return candidate.copy(
                    status = HiringStatus.WAITING_INTERVIEW_2_FEEDBACK,
                    platformSynced = false,
                )
            }
        }
        return candidate
    }

    fun isBottleneck(candidate: Candidate): Boolean {
        if (candidate.status.isTerminal) return !candidate.platformSynced
        return candidate.status.isWaiting || !candidate.platformSynced
    }

    fun bottleneckReason(candidate: Candidate): String? {
        if (!candidate.platformSynced) {
            return "Статус не отмечен на платформе найма"
        }
        if (candidate.status.isWaiting) {
            return candidate.status.label
        }
        return null
    }

    fun nextAction(candidate: Candidate): NextAction {
        if (!candidate.platformSynced) {
            return NextAction(
                title = "Обновить платформу найма",
                detail = "Синхронизируйте статус «${candidate.status.label}» и отметьте это в карточке.",
            )
        }
        return when (candidate.status) {
            HiringStatus.NEW_ON_PLATFORM -> NextAction(
                title = "Уведомить тимлидов",
                detail = "Разошлите лидам, что на платформе появилось резюме ${candidate.fullName}.",
            )
            HiringStatus.WAITING_LEADS -> NextAction(
                title = "Дождаться реакции лида",
                detail = "После положительного отклика переведите кандидата в ожидание слота.",
            )
            HiringStatus.WAITING_SLOT -> NextAction(
                title = "Согласовать слот",
                detail = "Предложите слоты интервью и согласуйте время с кандидатом.",
            )
            HiringStatus.INTERVIEW_1_SCHEDULED -> NextAction(
                title = "Дождаться собеседования 1",
                detail = "После начала встречи статус сам сменится на ожидание отзыва.",
            )
            HiringStatus.WAITING_INTERVIEW_1_FEEDBACK -> NextAction(
                title = "Запросить отзыв интервьюера",
                detail = "После отзыва решите, нужно ли тестовое задание.",
            )
            HiringStatus.TEST_SENT -> NextAction(
                title = "Проверить, взял ли кандидат тестовое",
                detail = "Когда кандидат начнёт работу, поставьте статус «Тестовое в работе».",
            )
            HiringStatus.TEST_IN_PROGRESS -> NextAction(
                title = "Дождаться тестового",
                detail = "После проверки зафиксируйте результат.",
            )
            HiringStatus.TEST_REVIEWED,
            HiringStatus.TEST_NOT_REQUIRED,
            -> NextAction(
                title = "Решить следующий шаг",
                detail = "Назначьте собеседование 2 или сразу отправьте кандидата на согласование.",
            )
            HiringStatus.INTERVIEW_2_SCHEDULED -> NextAction(
                title = "Дождаться собеседования 2",
                detail = "После начала встречи статус сам сменится на ожидание отзыва.",
            )
            HiringStatus.WAITING_INTERVIEW_2_FEEDBACK -> NextAction(
                title = "Запросить отзыв по собеседованию 2",
                detail = "Зафиксируйте рекомендацию к найму или отказ.",
            )
            HiringStatus.INTERVIEW_2_RECOMMENDED -> NextAction(
                title = "Отправить на согласование",
                detail = "Направьте кандидата лидеру кластера.",
            )
            HiringStatus.CLUSTER_REVIEW -> NextAction(
                title = "Дождаться решения лидера кластера",
                detail = "После ответа поставьте «Согласовано» или «Отклонено».",
            )
            HiringStatus.CLUSTER_APPROVED -> NextAction(
                title = "Запустить оформление",
                detail = "Отправьте данные кандидата на договор, форма 1/100.",
            )
            HiringStatus.ONBOARDING -> NextAction(
                title = "Контролировать оформление",
                detail = "Когда документы будут подписаны, обновите статус.",
            )
            HiringStatus.DOCUMENTS_SIGNED -> NextAction(
                title = "Отправить на проверку СБ",
                detail = "Передайте данные кандидата в службу безопасности.",
            )
            HiringStatus.SECURITY_CHECK -> NextAction(
                title = "Дождаться проверки СБ",
                detail = "Зафиксируйте, пройдена проверка или получен отказ.",
            )
            HiringStatus.SECURITY_PASSED -> NextAction(
                title = "Закрыть найм",
                detail = "После выхода поставьте статус «Принят в штат».",
            )
            HiringStatus.HIRED -> NextAction(
                title = "Кандидат принят",
                detail = "Процесс найма завершён.",
            )
            HiringStatus.CANDIDATE_DECLINED,
            HiringStatus.COMPANY_REJECTED,
            HiringStatus.CLUSTER_REJECTED,
            HiringStatus.SECURITY_REJECTED,
            HiringStatus.INTERVIEW_2_REJECTED,
            -> NextAction(
                title = "Процесс закрыт",
                detail = candidate.rejectReason.ifBlank { "Причина отказа должна быть указана." },
            )
        }
    }

    fun validateTransition(
        from: HiringStatus,
        to: HiringStatus,
        rejectReason: String,
        interview1At: Long?,
        interview2At: Long?,
        automatic: Boolean,
    ) {
        if (from == to) return
        if (!automatic && to !in allowedNext(from) && to != from) {
            throw PmException("Нельзя перейти из «${from.label}» в «${to.label}».")
        }
        if (to.requiresReason && rejectReason.isBlank()) {
            throw PmException("Для статуса «${to.label}» укажите причину.")
        }
        if (to == HiringStatus.INTERVIEW_1_SCHEDULED && interview1At == null) {
            throw PmException("Укажите дату и время собеседования 1.")
        }
        if (to == HiringStatus.INTERVIEW_2_SCHEDULED && interview2At == null) {
            throw PmException("Укажите дату и время собеседования 2.")
        }
    }
}
