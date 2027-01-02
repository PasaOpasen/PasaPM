package com.pasa.pm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pasa.pm.domain.DashboardRules
import com.pasa.pm.domain.DateFormats
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HistoryEntry
import com.pasa.pm.domain.HistoryKind
import com.pasa.pm.domain.TeamEstimate
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerSnapshot
import com.pasa.pm.domain.UrgentRules
import com.pasa.pm.ui.theme.HeroDark
import com.pasa.pm.ui.theme.Lime

private val pipelineSteps = listOf(
    TeamEstimateStatus.REQUEST_SENT,
    TeamEstimateStatus.IN_PROGRESS,
    TeamEstimateStatus.RECEIVED,
)

@Composable
fun ResplanDashboard(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    showCreate: Boolean,
    onCreateConsumed: () -> Unit,
    onOpen: (Long) -> Unit,
    onCreateProject: (String, String, Long?, List<Long>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val now = remember(snapshot) { System.currentTimeMillis() }
    val metrics = remember(snapshot, now) { DashboardRules.metrics(snapshot.projects, now) }
    val pipeline = remember(snapshot) { DashboardRules.pipeline(snapshot.projects) }
    val deadlines = remember(snapshot, now) { DashboardRules.upcomingDeadlines(snapshot.projects, now) }
    val urgent = remember(snapshot, now) { UrgentRules.resplanItems(snapshot.projects, now) }
    val updates = remember(snapshot) {
        DashboardRules.recentUpdates(snapshot.history.filter { it.kind == HistoryKind.PROJECT })
    }
    val projects = snapshot.projects.filter { query.isBlank() || it.number.contains(query, true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Сводка", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Активные", metrics.active.toString(), Modifier.weight(1f), accent = true)
                    MetricTile("Срочные", metrics.urgent.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Просроченные", metrics.overdue.toString(), Modifier.weight(1f))
                    MetricTile("Ждут ответа", metrics.waiting.toString(), Modifier.weight(1f))
                }
            }
        }
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Пайплайн оценок", style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pipeline.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(item.projects.toString(), style = MaterialTheme.typography.headlineSmall)
                                Text(item.status.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ближайшие дедлайны", style = MaterialTheme.typography.titleLarge)
                    if (deadlines.isEmpty()) {
                        Text("Открытых дедлайнов нет.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        deadlines.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpen(item.projectId) },
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TimelineDot(active = item.daysLeft <= 1)
                                Column(Modifier.weight(1f)) {
                                    Text(item.projectNumber, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${item.teamName} · ${DateFormats.formatDate(item.deadlineAt)}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DaysBadge(item.daysLeft, item.hint)
                            }
                        }
                    }
                }
            }
        }
        item {
            UrgentBlock(urgent, actionLabel = "Открыть") { onOpen(it.entityId) }
        }
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Последние обновления", style = MaterialTheme.typography.titleLarge)
                    if (updates.isEmpty()) {
                        Text("Пока нет записей.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        updates.forEach { entry ->
                            UpdateRow(entry) {
                                snapshot.projects.firstOrNull { it.id == entry.entityId }?.let { onOpen(it.id) }
                            }
                        }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Номер проекта") },
                singleLine = true,
            )
        }
        item { Text("Проекты", style = MaterialTheme.typography.titleLarge) }
        if (projects.isEmpty()) {
            item { Text("Проектов пока нет.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(projects, key = { it.id }) { project ->
            AppCard(onClick = { onOpen(project.id) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(project.number, style = MaterialTheme.typography.titleLarge)
                    StatusChip(
                        text = if (project.hasOverdue) "Просрочено" else project.overallStatus.label,
                        tone = projectStatusTone(project.overallStatus, project.hasOverdue),
                    )
                    Text(
                        if (project.estimates.isEmpty()) "Команды ещё не выбраны"
                        else project.estimates.joinToString(", ") { it.teamName },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    project.deadlineAt?.let {
                        Text(DateFormats.deadlineHint(it, now), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (showCreate) {
        ProjectEditorDialog(
            title = "Новый проект",
            teams = snapshot.teams,
            allowTeams = true,
            onDismiss = onCreateConsumed,
            onSave = { number, comment, deadline, teamIds ->
                onCreateProject(number, comment, deadline, teamIds)
                onCreateConsumed()
            },
        )
    }
}

@Composable
private fun UpdateRow(entry: HistoryEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TimelineDot(active = entry.automatic)
        Column {
            Text(entry.message, style = MaterialTheme.typography.bodyMedium)
            Text(
                DateFormats.formatDateTime(entry.at),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstimateEditorSheet(
    estimate: TeamEstimate,
    updates: List<HistoryEntry>,
    onDismiss: () -> Unit,
    onSave: (TeamEstimateStatus, Long?, EstimateResult?) -> Unit,
    onRemove: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var status by remember { mutableStateOf(estimate.status) }
    var deadlineAt by remember { mutableStateOf(estimate.deadlineAt) }
    var comment by remember { mutableStateOf(estimate.result?.comment.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    val stepStatus = when (status) {
        TeamEstimateStatus.OVERDUE -> estimate.previousOpenStatus.takeUnless { it == TeamEstimateStatus.OVERDUE }
            ?: TeamEstimateStatus.REQUEST_SENT
        TeamEstimateStatus.NOT_NEEDED -> null
        else -> status
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(estimate.teamName, style = MaterialTheme.typography.headlineSmall)
                    Text("Оценка команды", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Ещё")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Убрать команду") },
                        onClick = {
                            menu = false
                            confirmRemove = true
                        },
                    )
                }
            }
            Text("Статус", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pipelineSteps.forEach { step ->
                    val selected = stepStatus == step && status != TeamEstimateStatus.NOT_NEEDED
                    Text(
                        text = step.label,
                        color = if (selected) Color(0xFF161616) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Lime else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { status = step }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = status == TeamEstimateStatus.NOT_NEEDED,
                    onClick = { status = TeamEstimateStatus.NOT_NEEDED },
                    label = { Text("Ресурсы не требуются") },
                )
                FilterChip(
                    selected = status == TeamEstimateStatus.OVERDUE,
                    onClick = { status = TeamEstimateStatus.OVERDUE },
                    label = { Text("Просрочено") },
                )
            }
            Text("Дедлайн, необязательно", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text(deadlineAt?.let(DateFormats::formatDate) ?: "Выбрать дату")
            }
            Text(
                DateFormats.deadlineHint(deadlineAt, now),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (deadlineAt != null) {
                TextButton(onClick = { deadlineAt = null }) { Text("Убрать дедлайн") }
            }
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Комментарий") },
                minLines = 3,
            )
            if (updates.isNotEmpty()) {
                Text("Лента обновлений", style = MaterialTheme.typography.titleMedium)
                updates.take(5).forEach { entry ->
                    Text(
                        "${DateFormats.formatDateTime(entry.at)} · ${entry.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    if (status == TeamEstimateStatus.RECEIVED && comment.isBlank() &&
                        estimate.result?.hours == null && estimate.result?.sprints == null && estimate.result?.people == null
                    ) {
                        error = "Для полученной оценки укажите комментарий."
                        return@Button
                    }
                    val result = EstimateResult(
                        hours = estimate.result?.hours,
                        sprints = estimate.result?.sprints,
                        people = estimate.result?.people,
                        comment = comment,
                    )
                    onSave(status, deadlineAt, result)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Сохранить") }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
        }
    }
    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = deadlineAt?.let(DateFormats::datePickerUtcMillis)
                ?: DateFormats.datePickerUtcMillis(now),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { deadlineAt = DateFormats.deadlineFromDateMillis(it) }
                        showPicker = false
                    },
                ) { Text("Выбрать") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } },
        ) {
            DatePicker(state = pickerState)
        }
    }
    if (confirmRemove) {
        ConfirmDialog(
            title = "Убрать команду?",
            text = "Команда «${estimate.teamName}» будет убрана из оценки проекта.",
            confirmLabel = "Убрать",
            onDismiss = { confirmRemove = false },
            onConfirm = {
                confirmRemove = false
                onRemove()
            },
        )
    }
}

@Composable
fun HeroHint(text: String) {
    Text(
        text = text,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HeroDark)
            .padding(12.dp),
    )
}
