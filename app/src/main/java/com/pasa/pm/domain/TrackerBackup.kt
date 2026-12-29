package com.pasa.pm.domain

object TrackerBackup {
    const val FORMAT = 1

    fun encode(snapshot: TrackerSnapshot): String {
        val out = StringBuilder()
        out.append("{\n")
        out.append("  \"format\": ").append(FORMAT).append(",\n")
        out.append("  \"nextTeamId\": ").append(snapshot.nextTeamId).append(",\n")
        out.append("  \"nextProjectId\": ").append(snapshot.nextProjectId).append(",\n")
        out.append("  \"nextEstimateId\": ").append(snapshot.nextEstimateId).append(",\n")
        out.append("  \"nextCandidateId\": ").append(snapshot.nextCandidateId).append(",\n")
        out.append("  \"nextHistoryId\": ").append(snapshot.nextHistoryId).append(",\n")
        out.append("  \"teams\": ").append(encodeTeams(snapshot.teams)).append(",\n")
        out.append("  \"projects\": ").append(encodeProjects(snapshot.projects)).append(",\n")
        out.append("  \"candidates\": ").append(encodeCandidates(snapshot.candidates)).append(",\n")
        out.append("  \"history\": ").append(encodeHistory(snapshot.history)).append("\n")
        out.append("}\n")
        return out.toString()
    }

    fun decode(text: String): TrackerSnapshot {
        val root = JsonLite.parse(text).asObject("корень")
        val format = root.long("format")
        if (format != FORMAT.toLong()) {
            throw PmException("Этот файл копии приложение не понимает.")
        }
        return TrackerSnapshot(
            teams = root.array("teams").map { item ->
                val obj = item.asObject("команда")
                Team(id = obj.long("id"), name = obj.string("name"))
            },
            projects = root.array("projects").map { item ->
                val obj = item.asObject("проект")
                ResourceProject(
                    id = obj.long("id"),
                    number = obj.string("number"),
                    name = obj.string("name"),
                    source = enumValue(obj.string("source")),
                    sourceRef = obj.string("sourceRef"),
                    createdAt = obj.long("createdAt"),
                    comment = obj.stringOrDefault("comment", ""),
                    deadlineAt = obj.longOrNull("deadlineAt"),
                    estimates = obj.array("estimates").map { estimateItem ->
                        val estimate = estimateItem.asObject("оценка")
                        TeamEstimate(
                            id = estimate.long("id"),
                            projectId = estimate.long("projectId"),
                            teamId = estimate.long("teamId"),
                            teamName = estimate.string("teamName"),
                            status = enumValue(estimate.string("status")),
                            deadlineAt = estimate.longOrNull("deadlineAt"),
                            result = estimate.objOrNull("result")?.let { result ->
                                EstimateResult(
                                    hours = result.doubleOrNull("hours"),
                                    sprints = result.doubleOrNull("sprints"),
                                    people = result.doubleOrNull("people"),
                                    comment = result.string("comment"),
                                )
                            },
                            previousOpenStatus = enumValue(estimate.string("previousOpenStatus")),
                            requestSentAt = estimate.longOrNull("requestSentAt"),
                        )
                    },
                )
            },
            candidates = root.array("candidates").map { item ->
                val obj = item.asObject("кандидат")
                Candidate(
                    id = obj.long("id"),
                    fullName = obj.string("fullName"),
                    vacancy = obj.stringOrDefault("vacancy", ""),
                    resumeReceivedAt = obj.long("resumeReceivedAt"),
                    teamLead = obj.stringOrDefault("teamLead", ""),
                    platformUrl = obj.stringOrDefault("platformUrl", ""),
                    interview1At = obj.longOrNull("interview1At"),
                    interview2At = obj.longOrNull("interview2At"),
                    status = HiringStatus.parse(obj.string("status")),
                    rejectReason = obj.string("rejectReason"),
                    platformSynced = obj.bool("platformSynced"),
                    notes = obj.string("notes"),
                    grade = CandidateGrade.parse(obj.stringOrDefault("grade", "MIDDLE")),
                    interview1Interviewer = obj.stringOrDefault("interview1Interviewer", ""),
                    interview1Team = obj.stringOrDefault("interview1Team", ""),
                    interview2Interviewer = obj.stringOrDefault("interview2Interviewer", ""),
                    interview2Team = obj.stringOrDefault("interview2Team", ""),
                    interview1Feedback = obj.stringOrDefault("interview1Feedback", ""),
                    interview2Feedback = obj.stringOrDefault("interview2Feedback", ""),
                    rejectedAt = obj.longOrNull("rejectedAt"),
                )
            },
            history = root.array("history").map { item ->
                val obj = item.asObject("история")
                HistoryEntry(
                    id = obj.long("id"),
                    kind = enumValue(obj.string("kind")),
                    entityId = obj.long("entityId"),
                    at = obj.long("at"),
                    message = obj.string("message"),
                    automatic = obj.bool("automatic"),
                )
            },
            nextTeamId = root.long("nextTeamId"),
            nextProjectId = root.long("nextProjectId"),
            nextEstimateId = root.long("nextEstimateId"),
            nextCandidateId = root.long("nextCandidateId"),
            nextHistoryId = root.long("nextHistoryId"),
        )
    }

    fun hasUserData(snapshot: TrackerSnapshot): Boolean {
        return snapshot.projects.isNotEmpty() ||
            snapshot.candidates.isNotEmpty() ||
            snapshot.history.isNotEmpty() ||
            snapshot.teams.isNotEmpty()
    }

    private fun encodeTeams(teams: List<Team>): String {
        return teams.joinToString(prefix = "[", postfix = "]") { team ->
            """{"id":${team.id},"name":${quote(team.name)}}"""
        }
    }

    private fun encodeProjects(projects: List<ResourceProject>): String {
        return projects.joinToString(prefix = "[", postfix = "]") { project ->
            buildString {
                append("{")
                append("\"id\":").append(project.id).append(",")
                append("\"number\":").append(quote(project.number)).append(",")
                append("\"name\":").append(quote(project.name)).append(",")
                append("\"source\":").append(quote(project.source.name)).append(",")
                append("\"sourceRef\":").append(quote(project.sourceRef)).append(",")
                append("\"createdAt\":").append(project.createdAt).append(",")
                append("\"comment\":").append(quote(project.comment)).append(",")
                append("\"deadlineAt\":").append(project.deadlineAt ?: "null").append(",")
                append("\"estimates\":")
                append(
                    project.estimates.joinToString(prefix = "[", postfix = "]") { estimate ->
                        buildString {
                            append("{")
                            append("\"id\":").append(estimate.id).append(",")
                            append("\"projectId\":").append(estimate.projectId).append(",")
                            append("\"teamId\":").append(estimate.teamId).append(",")
                            append("\"teamName\":").append(quote(estimate.teamName)).append(",")
                            append("\"status\":").append(quote(estimate.status.name)).append(",")
                            append("\"deadlineAt\":").append(estimate.deadlineAt ?: "null").append(",")
                            append("\"requestSentAt\":").append(estimate.requestSentAt ?: "null").append(",")
                            append("\"previousOpenStatus\":").append(quote(estimate.previousOpenStatus.name)).append(",")
                            append("\"result\":")
                            val result = estimate.result
                            if (result == null) {
                                append("null")
                            } else {
                                append("{")
                                append("\"hours\":").append(result.hours ?: "null").append(",")
                                append("\"sprints\":").append(result.sprints ?: "null").append(",")
                                append("\"people\":").append(result.people ?: "null").append(",")
                                append("\"comment\":").append(quote(result.comment))
                                append("}")
                            }
                            append("}")
                        }
                    },
                )
                append("}")
            }
        }
    }

    private fun encodeCandidates(candidates: List<Candidate>): String {
        return candidates.joinToString(prefix = "[", postfix = "]") { candidate ->
            buildString {
                append("{")
                append("\"id\":").append(candidate.id).append(",")
                append("\"fullName\":").append(quote(candidate.fullName)).append(",")
                append("\"vacancy\":").append(quote(candidate.vacancy)).append(",")
                append("\"resumeReceivedAt\":").append(candidate.resumeReceivedAt).append(",")
                append("\"teamLead\":").append(quote(candidate.teamLead)).append(",")
                append("\"platformUrl\":").append(quote(candidate.platformUrl)).append(",")
                append("\"interview1At\":").append(candidate.interview1At ?: "null").append(",")
                append("\"interview2At\":").append(candidate.interview2At ?: "null").append(",")
                append("\"status\":").append(quote(candidate.status.name)).append(",")
                append("\"rejectReason\":").append(quote(candidate.rejectReason)).append(",")
                append("\"platformSynced\":").append(candidate.platformSynced).append(",")
                append("\"notes\":").append(quote(candidate.notes)).append(",")
                append("\"grade\":").append(quote(candidate.grade.name)).append(",")
                append("\"interview1Interviewer\":").append(quote(candidate.interview1Interviewer)).append(",")
                append("\"interview1Team\":").append(quote(candidate.interview1Team)).append(",")
                append("\"interview2Interviewer\":").append(quote(candidate.interview2Interviewer)).append(",")
                append("\"interview2Team\":").append(quote(candidate.interview2Team)).append(",")
                append("\"interview1Feedback\":").append(quote(candidate.interview1Feedback)).append(",")
                append("\"interview2Feedback\":").append(quote(candidate.interview2Feedback)).append(",")
                append("\"rejectedAt\":").append(candidate.rejectedAt ?: "null")
                append("}")
            }
        }
    }

    private fun encodeHistory(history: List<HistoryEntry>): String {
        return history.joinToString(prefix = "[", postfix = "]") { entry ->
            buildString {
                append("{")
                append("\"id\":").append(entry.id).append(",")
                append("\"kind\":").append(quote(entry.kind.name)).append(",")
                append("\"entityId\":").append(entry.entityId).append(",")
                append("\"at\":").append(entry.at).append(",")
                append("\"message\":").append(quote(entry.message)).append(",")
                append("\"automatic\":").append(entry.automatic)
                append("}")
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumValue(name: String): T {
        return enumValues<T>().firstOrNull { it.name == name }
            ?: throw PmException("В копии неизвестное значение «$name».")
    }

    private fun quote(value: String): String {
        val escaped = buildString {
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        return "\"$escaped\""
    }
}

internal sealed class JsonValue {
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue()
    data class Arr(val items: List<JsonValue>) : JsonValue()
    data class Str(val value: String) : JsonValue()
    data class Num(val value: String) : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    data object Null : JsonValue()

    fun asObject(label: String): Obj = this as? Obj ?: throw PmException("В копии ожидался объект: $label.")
}

internal fun JsonValue.Obj.string(key: String): String {
    return when (val value = fields[key] ?: throw PmException("В копии нет поля «$key».")) {
        is JsonValue.Str -> value.value
        else -> throw PmException("Поле «$key» должно быть текстом.")
    }
}

internal fun JsonValue.Obj.stringOrDefault(key: String, default: String): String {
    return when (val value = fields[key] ?: return default) {
        JsonValue.Null -> default
        is JsonValue.Str -> value.value
        else -> throw PmException("Поле «$key» должно быть текстом.")
    }
}

internal fun JsonValue.Obj.long(key: String): Long {
    return longOrNull(key) ?: throw PmException("Поле «$key» должно быть числом.")
}

internal fun JsonValue.Obj.longOrNull(key: String): Long? {
    return when (val value = fields[key] ?: JsonValue.Null) {
        JsonValue.Null -> null
        is JsonValue.Num -> value.value.toLongOrNull() ?: throw PmException("Поле «$key» должно быть числом.")
        else -> throw PmException("Поле «$key» должно быть числом.")
    }
}

internal fun JsonValue.Obj.doubleOrNull(key: String): Double? {
    return when (val value = fields[key] ?: JsonValue.Null) {
        JsonValue.Null -> null
        is JsonValue.Num -> value.value.toDoubleOrNull() ?: throw PmException("Поле «$key» должно быть числом.")
        else -> throw PmException("Поле «$key» должно быть числом.")
    }
}

internal fun JsonValue.Obj.bool(key: String): Boolean {
    return when (val value = fields[key] ?: throw PmException("В копии нет поля «$key».")) {
        is JsonValue.Bool -> value.value
        else -> throw PmException("Поле «$key» должно быть да/нет.")
    }
}

internal fun JsonValue.Obj.array(key: String): List<JsonValue> {
    return when (val value = fields[key] ?: throw PmException("В копии нет поля «$key».")) {
        is JsonValue.Arr -> value.items
        else -> throw PmException("Поле «$key» должно быть списком.")
    }
}

internal fun JsonValue.Obj.objOrNull(key: String): JsonValue.Obj? {
    return when (val value = fields[key] ?: JsonValue.Null) {
        JsonValue.Null -> null
        is JsonValue.Obj -> value
        else -> throw PmException("Поле «$key» должно быть объектом.")
    }
}

internal object JsonLite {
    fun parse(text: String): JsonValue {
        val parser = Parser(text)
        val value = parser.parseValue()
        parser.skipWs()
        if (!parser.done) throw PmException("Файл копии повреждён.")
        return value
    }

    private class Parser(private val text: String) {
        private var index = 0
        val done: Boolean get() = index >= text.length

        fun skipWs() {
            while (index < text.length && text[index].isWhitespace()) index++
        }

        fun parseValue(): JsonValue {
            skipWs()
            if (done) throw PmException("Файл копии повреждён.")
            return when (text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonValue.Str(parseString())
                't' -> parseLiteral("true", JsonValue.Bool(true))
                'f' -> parseLiteral("false", JsonValue.Bool(false))
                'n' -> parseLiteral("null", JsonValue.Null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw PmException("Файл копии повреждён.")
            }
        }

        private fun parseObject(): JsonValue.Obj {
            expect('{')
            skipWs()
            val fields = linkedMapOf<String, JsonValue>()
            if (peek('}')) {
                index++
                return JsonValue.Obj(fields)
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                fields[key] = parseValue()
                skipWs()
                when {
                    peek(',') -> index++
                    peek('}') -> {
                        index++
                        return JsonValue.Obj(fields)
                    }
                    else -> throw PmException("Файл копии повреждён.")
                }
            }
        }

        private fun parseArray(): JsonValue.Arr {
            expect('[')
            skipWs()
            val items = mutableListOf<JsonValue>()
            if (peek(']')) {
                index++
                return JsonValue.Arr(items)
            }
            while (true) {
                items += parseValue()
                skipWs()
                when {
                    peek(',') -> index++
                    peek(']') -> {
                        index++
                        return JsonValue.Arr(items)
                    }
                    else -> throw PmException("Файл копии повреждён.")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val out = StringBuilder()
            while (index < text.length) {
                val ch = text[index++]
                when (ch) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (done) throw PmException("Файл копии повреждён.")
                        when (val escaped = text[index++]) {
                            '"', '\\', '/' -> out.append(escaped)
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            else -> throw PmException("Файл копии повреждён.")
                        }
                    }
                    else -> out.append(ch)
                }
            }
            throw PmException("Файл копии повреждён.")
        }

        private fun parseNumber(): JsonValue.Num {
            val start = index
            if (peek('-')) index++
            while (index < text.length && (text[index].isDigit() || text[index] == '.')) index++
            val raw = text.substring(start, index)
            if (raw.isEmpty() || raw == "-" || raw.toDoubleOrNull() == null) {
                throw PmException("Файл копии повреждён.")
            }
            return JsonValue.Num(raw)
        }

        private fun parseLiteral(literal: String, value: JsonValue): JsonValue {
            if (!text.startsWith(literal, index)) throw PmException("Файл копии повреждён.")
            index += literal.length
            return value
        }

        private fun expect(ch: Char) {
            skipWs()
            if (done || text[index] != ch) throw PmException("Файл копии повреждён.")
            index++
        }

        private fun peek(ch: Char): Boolean = index < text.length && text[index] == ch
    }
}
