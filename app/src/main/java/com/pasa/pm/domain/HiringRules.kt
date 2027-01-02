package com.pasa.pm.domain

object HiringRules {
    fun allowedNext(status: HiringStatus): List<HiringStatus> {
        val next = when (status) {
            HiringStatus.NEW -> listOf(HiringStatus.INTERVIEW_1)
            HiringStatus.INTERVIEW_1 -> listOf(HiringStatus.WAITING_FEEDBACK_1)
            HiringStatus.WAITING_FEEDBACK_1 -> listOf(
                HiringStatus.TEST,
                HiringStatus.INTERVIEW_2,
                HiringStatus.APPROVAL,
            )
            HiringStatus.TEST -> listOf(HiringStatus.WAITING_TEST)
            HiringStatus.WAITING_TEST -> listOf(
                HiringStatus.INTERVIEW_2,
                HiringStatus.APPROVAL,
            )
            HiringStatus.INTERVIEW_2 -> listOf(HiringStatus.WAITING_FEEDBACK_2)
            HiringStatus.WAITING_FEEDBACK_2 -> listOf(HiringStatus.APPROVAL)
            HiringStatus.APPROVAL -> listOf(HiringStatus.ONBOARDING)
            HiringStatus.ONBOARDING -> listOf(HiringStatus.ONBOARDING_FORM)
            HiringStatus.ONBOARDING_FORM -> listOf(HiringStatus.HIRED)
            HiringStatus.HIRED,
            HiringStatus.REJECTED,
            -> emptyList()
        }
        return if (status.isTerminal) next else next + HiringStatus.REJECTED
    }

    fun applyInterviewTime(candidate: Candidate, now: Long): Candidate {
        if (candidate.status == HiringStatus.INTERVIEW_1) {
            val at = candidate.interview1At ?: return candidate
            if (now >= at) {
                return candidate.copy(
                    status = HiringStatus.WAITING_FEEDBACK_1,
                    platformSynced = false,
                )
            }
        }
        if (candidate.status == HiringStatus.INTERVIEW_2) {
            val at = candidate.interview2At ?: return candidate
            if (now >= at) {
                return candidate.copy(
                    status = HiringStatus.WAITING_FEEDBACK_2,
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
            return "Необходимо обновить на платформе найма"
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
                detail = "Необходимо обновить на платформе найма.",
            )
        }
        return when (candidate.status) {
            HiringStatus.NEW -> NextAction(
                title = "Назначить собеседование 1",
                detail = "Укажите дату, время, ФИО собеседующего и его команду.",
            )
            HiringStatus.INTERVIEW_1 -> NextAction(
                title = "Дождаться собеседования 1",
                detail = "После начала встречи статус сам сменится на ожидание отзыва.",
            )
            HiringStatus.WAITING_FEEDBACK_1 -> NextAction(
                title = "Зафиксировать фидбек",
                detail = "Пора узнать обратную связь по кандидату ${candidate.fullName}.",
            )
            HiringStatus.TEST -> NextAction(
                title = "Отправить тестовое",
                detail = "После отправки переведите кандидата в «Ожидание тестового».",
            )
            HiringStatus.WAITING_TEST -> NextAction(
                title = "Дождаться тестового",
                detail = "Когда ответ придёт, назначьте собеседование 2 или отправьте на согласование.",
            )
            HiringStatus.INTERVIEW_2 -> NextAction(
                title = "Дождаться собеседования 2",
                detail = "После начала встречи статус сам сменится на ожидание отзыва.",
            )
            HiringStatus.WAITING_FEEDBACK_2 -> NextAction(
                title = "Зафиксировать фидбек",
                detail = "Пора узнать обратную связь по кандидату ${candidate.fullName}.",
            )
            HiringStatus.APPROVAL -> NextAction(
                title = "Дождаться решения лидера кластера",
                detail = "После согласования у лидера кластера переведите кандидата в оформление.",
            )
            HiringStatus.ONBOARDING -> NextAction(
                title = "Начать оформление на 1/100",
                detail = "Когда стартует оформление, переведите кандидата на форму 1/100.",
            )
            HiringStatus.ONBOARDING_FORM -> NextAction(
                title = "Закрыть оформление",
                detail = "После выхода поставьте статус «Принят».",
            )
            HiringStatus.HIRED -> NextAction(
                title = "Кандидат принят",
                detail = "Процесс найма завершён.",
            )
            HiringStatus.REJECTED -> NextAction(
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
        interview1Interviewer: String,
        interview1Team: String,
        interview2Interviewer: String,
        interview2Team: String,
        feedback: String,
        automatic: Boolean,
    ) {
        if (from == to) return
        if (!automatic && to !in allowedNext(from) && to != from) {
            throw PmException("Нельзя перейти из «${from.label}» в «${to.label}».")
        }
        if (to.requiresReason && rejectReason.isBlank()) {
            throw PmException("Для статуса «${to.label}» укажите причину.")
        }
        if (to == HiringStatus.INTERVIEW_1) {
            if (interview1At == null) throw PmException("Укажите дату и время собеседования 1.")
            if (interview1Interviewer.isBlank()) throw PmException("Укажите ФИО собеседующего.")
            if (interview1Team.isBlank()) throw PmException("Укажите команду собеседующего.")
        }
        if (to == HiringStatus.INTERVIEW_2) {
            if (interview2At == null) throw PmException("Укажите дату и время собеседования 2.")
            if (interview2Interviewer.isBlank()) throw PmException("Укажите ФИО собеседующего.")
            if (interview2Team.isBlank()) throw PmException("Укажите команду собеседующего.")
        }
        if (!automatic && from.needsInterviewFeedback && to != HiringStatus.REJECTED && feedback.isBlank()) {
            throw PmException("Зафиксируйте полученный фидбек.")
        }
    }

    fun interviewPassedAt(candidate: Candidate): Long? {
        return when (candidate.status) {
            HiringStatus.WAITING_FEEDBACK_1 -> candidate.interview1At
            HiringStatus.WAITING_FEEDBACK_2 -> candidate.interview2At
            else -> null
        }
    }
}
