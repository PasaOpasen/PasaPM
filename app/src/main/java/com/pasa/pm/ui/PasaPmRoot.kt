package com.pasa.pm.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pasa.pm.BuildConfig
import com.pasa.pm.data.AppDocs
import com.pasa.pm.data.SettingsStore
import com.pasa.pm.domain.Candidate
import com.pasa.pm.domain.CandidateGrade
import com.pasa.pm.domain.DateFormats
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HiringRules
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.HistoryKind
import com.pasa.pm.domain.ResplanRules
import com.pasa.pm.domain.ResourceProject
import com.pasa.pm.domain.Team
import com.pasa.pm.domain.TeamEstimate
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerSnapshot
import com.pasa.pm.domain.UrgentRules

private enum class Tab(val label: String) {
    PROJECTS("Респланы"),
    HIRING("Найм"),
}

private sealed class Screen {
    data object Tabs : Screen()
    data class Project(val id: Long) : Screen()
    data class Candidate(val id: Long) : Screen()
    data object Teams : Screen()
    data object Settings : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasaPmRoot(
    viewModel: PmViewModel,
    settings: SettingsStore,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(Tab.PROJECTS) }
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }
    var showIntro by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingBackupText
        pendingBackupText = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Не удалось записать файл.")
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull()
        if (text.isNullOrBlank()) {
            pendingRestore = ""
        } else {
            pendingRestore = text
        }
    }
    val introText = remember { runCatching { AppDocs.read(context, "INTRO.md") }.getOrDefault("") }
    val guideText = remember { runCatching { AppDocs.read(context, "GUIDE.md") }.getOrDefault("") }
    val changelogText = remember { runCatching { AppDocs.read(context, "CHANGELOG.md") }.getOrDefault("") }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.tickAutomatic()
    }

    LaunchedEffect(state.loading, introText) {
        if (!state.loading && introText.isNotBlank() && settings.introSeenText() != introText) {
            showIntro = true
        }
        if (!state.loading) {
            val previous = settings.lastVersionCode()
            if (previous != 0 && previous != BuildConfig.VERSION_CODE) {
                showChangelog = true
            }
            settings.setLastVersionCode(BuildConfig.VERSION_CODE)
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.consumeMessage()
    }

    BackHandler(enabled = screen != Screen.Tabs || showIntro || showGuide || showChangelog) {
        when {
            showIntro -> {
                settings.setIntroSeenText(introText)
                showIntro = false
            }
            showGuide -> showGuide = false
            showChangelog -> showChangelog = false
            else -> screen = Screen.Tabs
        }
    }

    val snapshot = state.snapshot
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (val current = screen) {
                            Screen.Tabs -> tab.label
                            is Screen.Project -> snapshot?.projects?.firstOrNull { it.id == current.id }?.number ?: "Проект"
                            is Screen.Candidate -> snapshot?.candidates?.firstOrNull { it.id == current.id }?.fullName ?: "Кандидат"
                            Screen.Teams -> "Команды"
                            Screen.Settings -> "Настройки"
                        },
                    )
                },
                navigationIcon = {
                    if (screen != Screen.Tabs) {
                        IconButton(onClick = { screen = Screen.Tabs }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                actions = {
                    if (screen == Screen.Tabs) {
                        IconButton(onClick = { screen = Screen.Settings }) {
                            Icon(Icons.Default.Settings, contentDescription = "Настройки")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (screen == Screen.Tabs) {
                NavigationBar {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = {
                                Icon(
                                    when (item) {
                                        Tab.PROJECTS -> Icons.Default.Work
                                        Tab.HIRING -> Icons.Default.Person
                                    },
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.loading || snapshot == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Загружаю данные…")
            }
        } else {
            when (val current = screen) {
                Screen.Tabs -> when (tab) {
                    Tab.PROJECTS -> ResplanDashboard(
                        snapshot = snapshot,
                        padding = padding,
                        viewModel = viewModel,
                        onOpen = { screen = Screen.Project(it) },
                        onTeams = { screen = Screen.Teams },
                    )
                    Tab.HIRING -> HiringDashboard(
                        snapshot = snapshot,
                        padding = padding,
                        viewModel = viewModel,
                        onOpen = { screen = Screen.Candidate(it) },
                    )
                }
                is Screen.Project -> ProjectDetailScreen(
                    project = snapshot.projects.firstOrNull { it.id == current.id },
                    teams = snapshot.teams,
                    history = snapshot.history.filter { it.kind == HistoryKind.PROJECT && it.entityId == current.id },
                    padding = padding,
                    viewModel = viewModel,
                    onDeleted = { screen = Screen.Tabs },
                )
                is Screen.Candidate -> CandidateDetailScreen(
                    candidate = snapshot.candidates.firstOrNull { it.id == current.id },
                    history = snapshot.history.filter { it.kind == HistoryKind.CANDIDATE && it.entityId == current.id },
                    padding = padding,
                    viewModel = viewModel,
                    onDeleted = { screen = Screen.Tabs },
                )
                Screen.Teams -> TeamsScreen(
                    snapshot = snapshot,
                    padding = padding,
                    viewModel = viewModel,
                )
                Screen.Settings -> SettingsScreen(
                    padding = padding,
                    onGuide = { showGuide = true },
                    onChangelog = { showChangelog = true },
                    onSaveBackup = {
                        viewModel.exportBackup { text ->
                            pendingBackupText = text
                            saveBackupLauncher.launch("PasaPM-backup.json")
                        }
                    },
                    onRestoreBackup = {
                        openBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                    },
                )
            }
        }
    }

    if (showIntro) {
        DocDialog(
            title = "Как устроено приложение",
            text = introText,
            confirm = "Понятно",
            onDismiss = {
                settings.setIntroSeenText(introText)
                showIntro = false
            },
        )
    }
    if (showGuide) {
        DocDialog("Руководство", guideText, "Закрыть") { showGuide = false }
    }
    if (showChangelog) {
        DocDialog("Список изменений", changelogText, "Закрыть") { showChangelog = false }
    }
    pendingRestore?.let { text ->
        ConfirmDialog(
            title = "Восстановить копию?",
            text = if (text.isBlank()) {
                "Файл не прочитался. Текущие данные не изменятся."
            } else {
                "Текущие проекты, кандидаты, команды и история будут заменены данными из файла."
            },
            confirmLabel = if (text.isBlank()) "Понятно" else "Восстановить",
            onDismiss = { pendingRestore = null },
            onConfirm = {
                if (text.isNotBlank()) {
                    viewModel.restoreBackup(text)
                }
                pendingRestore = null
            },
        )
    }
}

@Composable
private fun ResplanDashboard(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onOpen: (Long) -> Unit,
    onTeams: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    val now = remember(snapshot) { System.currentTimeMillis() }
    val urgent = remember(snapshot, now) { UrgentRules.resplanItems(snapshot.projects, now) }
    val projects = snapshot.projects.filter { project ->
        query.isBlank() || project.number.contains(query, true)
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            UrgentBlock(urgent) { item -> onOpen(item.entityId) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showCreate = true }, modifier = Modifier.weight(1f)) {
                    Text("Добавить проект")
                }
                OutlinedButton(onClick = onTeams) {
                    Icon(Icons.Default.Groups, contentDescription = null)
                    Text("Команды", modifier = Modifier.padding(start = 6.dp))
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
        if (projects.isEmpty()) {
            item { Text("Проектов пока нет.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(projects, key = { it.id }) { project ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(project.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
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
                }
            }
        }
    }
    if (showCreate) {
        ProjectEditorDialog(
            title = "Новый проект",
            teams = snapshot.teams,
            allowTeams = true,
            onDismiss = { showCreate = false },
            onSave = { number, comment, deadline, teamIds ->
                viewModel.addProject(number, comment, deadline, teamIds)
                showCreate = false
            },
        )
    }
}

@Composable
private fun HiringDashboard(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onOpen: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var rejectsExpanded by remember { mutableStateOf(false) }
    val urgent = remember(snapshot) { UrgentRules.hiringItems(snapshot.candidates) }
    val matching = snapshot.candidates.filter { candidate ->
        query.isBlank() || candidate.fullName.contains(query, true)
    }
    val active = matching.filterNot { it.status.isRejected }
    val rejected = matching.filter { it.status.isRejected }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            UrgentBlock(urgent) { item -> onOpen(item.entityId) }
        }
        item {
            Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Добавить кандидата")
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("ФИО кандидата") },
                singleLine = true,
            )
        }
        if (active.isEmpty()) {
            item { Text("Активных кандидатов пока нет.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(active, key = { it.id }) { candidate ->
            CandidateCard(candidate = candidate, onOpen = onOpen)
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { rejectsExpanded = !rejectsExpanded },
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (rejectsExpanded) "Отказы · скрыть" else "Отказы · ${rejected.size}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (!rejectsExpanded) {
                        Text(
                            "Список свёрнут, чтобы не мешать активным кандидатам.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (rejectsExpanded) {
            if (rejected.isEmpty()) {
                item { Text("Отказных кандидатов нет.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(rejected, key = { "reject-${it.id}" }) { candidate ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(candidate.id) },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(candidate.fullName, style = MaterialTheme.typography.titleMedium)
                        Text("Грейд: ${candidate.grade.label}")
                        Text("Дата: ${DateFormats.formatDate(candidate.rejectedAt ?: candidate.resumeReceivedAt)}")
                        Text("Причина: ${candidate.rejectReason.ifBlank { "не указана" }}")
                        if (!candidate.platformSynced) PlatformSyncBadge()
                    }
                }
            }
        }
    }
    if (showCreate) {
        CandidateCreateDialog(
            onDismiss = { showCreate = false },
            onSave = { name, grade, date, notes ->
                viewModel.addCandidate(name, grade, date, notes)
                showCreate = false
            },
        )
    }
}

@Composable
private fun CandidateCard(
    candidate: Candidate,
    onOpen: (Long) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(candidate.id) },
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(candidate.fullName, style = MaterialTheme.typography.titleLarge)
            Text(
                "${candidate.grade.label} · ${DateFormats.formatDate(candidate.resumeReceivedAt)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusChip(candidate.status.label, hiringStatusTone(candidate.status, candidate.platformSynced))
            if (!candidate.platformSynced) PlatformSyncBadge()
        }
    }
}

@Composable
private fun TeamsScreen(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    viewModel: PmViewModel,
) {
    var showCreate by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<Team?>(null) }
    var delete by remember { mutableStateOf<Team?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Эти команды можно выбрать при создании проекта.")
        Button(onClick = { showCreate = true }) {
            Text("Добавить команду")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(snapshot.teams.sortedBy { it.name.lowercase() }, key = { it.id }) { team ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(team.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { rename = team }) { Text("Имя") }
                        TextButton(onClick = { delete = team }) { Text("Удалить") }
                    }
                }
            }
        }
    }
    if (showCreate) {
        TextPromptDialog("Новая команда", "Название", onDismiss = { showCreate = false }) {
            viewModel.addTeam(it)
            showCreate = false
        }
    }
    rename?.let { team ->
        TextPromptDialog("Переименовать команду", "Название", team.name, onDismiss = { rename = null }) {
            viewModel.renameTeam(team.id, it)
            rename = null
        }
    }
    delete?.let { team ->
        ConfirmDialog(
            title = "Удалить команду?",
            text = "Команда «${team.name}» будет удалена, если она не участвует в оценке.",
            onDismiss = { delete = null },
            onConfirm = {
                viewModel.deleteTeam(team.id)
                delete = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectDetailScreen(
    project: ResourceProject?,
    teams: List<Team>,
    history: List<com.pasa.pm.domain.HistoryEntry>,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onDeleted: () -> Unit,
) {
    if (project == null) {
        Text("Проект не найден", modifier = Modifier.padding(padding).padding(16.dp))
        return
    }
    var edit by remember { mutableStateOf(false) }
    var addTeam by remember { mutableStateOf(false) }
    var editEstimate by remember { mutableStateOf<TeamEstimate?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val next = ResplanRules.nextAction(project)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(project.number, style = MaterialTheme.typography.headlineSmall)
        StatusChip(
            text = if (project.hasOverdue) "Просрочено" else project.overallStatus.label,
            tone = projectStatusTone(project.overallStatus, project.hasOverdue),
        )
        project.deadlineAt?.let { Text("Дедлайн: ${DateFormats.formatDate(it)}") }
        if (project.comment.isNotBlank()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Комментарий", style = MaterialTheme.typography.titleMedium)
                    Text(project.comment)
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Следующее действие", style = MaterialTheme.typography.titleMedium)
                Text(next.title)
                Text(next.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row {
            TextButton(onClick = { edit = true }) { Text("Изменить") }
            TextButton(onClick = { addTeam = true }) { Text("Добавить команду") }
            TextButton(onClick = { confirmDelete = true }) { Text("Удалить") }
        }
        Text("Команды", style = MaterialTheme.typography.titleMedium)
        if (project.estimates.isEmpty()) {
            Text("Команды ещё не добавлены.")
        }
        project.estimates.forEach { estimate ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editEstimate = estimate },
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(estimate.teamName, style = MaterialTheme.typography.titleMedium)
                    StatusChip(estimate.status.label, teamStatusTone(estimate.status))
                    estimate.deadlineAt?.let { Text("Дедлайн: ${DateFormats.formatDate(it)}") }
                    estimate.result?.summary()?.takeIf { it.isNotBlank() }?.let { Text(it) }
                }
            }
        }
        Text("История", style = MaterialTheme.typography.titleMedium)
        history.sortedByDescending { it.at }.forEach { entry ->
            Text(
                "${DateFormats.formatDateTime(entry.at)} · ${entry.message}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (edit) {
        ProjectEditorDialog(
            title = "Проект",
            number = project.number,
            comment = project.comment,
            deadlineAt = project.deadlineAt,
            teams = emptyList(),
            allowTeams = false,
            onDismiss = { edit = false },
            onSave = { number, comment, deadline, _ ->
                viewModel.updateProject(project.id, number, comment, deadline)
                edit = false
            },
        )
    }
    if (addTeam) {
        AddTeamToProjectDialog(
            teams = teams.filter { team -> project.estimates.none { it.teamId == team.id } },
            defaultDeadline = project.deadlineAt,
            onDismiss = { addTeam = false },
            onSave = { teamId, deadline ->
                viewModel.addTeamToProject(project.id, teamId, deadline)
                addTeam = false
            },
        )
    }
    editEstimate?.let { estimate ->
        EstimateEditorDialog(
            estimate = estimate,
            onDismiss = { editEstimate = null },
            onSave = { status, deadline, result ->
                viewModel.updateEstimate(estimate.id, status, deadline, result)
                editEstimate = null
            },
            onRemove = {
                viewModel.removeTeamFromProject(estimate.id)
                editEstimate = null
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Удалить проект?",
            text = "Проект ${project.number} и его оценки будут удалены.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                viewModel.deleteProject(project.id)
                confirmDelete = false
                onDeleted()
            },
        )
    }
}

@Composable
private fun CandidateDetailScreen(
    candidate: Candidate?,
    history: List<com.pasa.pm.domain.HistoryEntry>,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onDeleted: () -> Unit,
) {
    if (candidate == null) {
        Text("Кандидат не найден", modifier = Modifier.padding(padding).padding(16.dp))
        return
    }
    var edit by remember { mutableStateOf(false) }
    var changeStatus by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val next = HiringRules.nextAction(candidate)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(candidate.fullName, style = MaterialTheme.typography.headlineSmall)
        StatusChip(candidate.status.label, hiringStatusTone(candidate.status, candidate.platformSynced))
        if (!candidate.platformSynced) {
            PlatformSyncBadge()
            Button(onClick = { viewModel.markPlatformSynced(candidate.id, true) }) {
                Text("Обновлено")
            }
        }
        Text("Грейд: ${candidate.grade.label}")
        Text("Дата добавления: ${DateFormats.formatDate(candidate.resumeReceivedAt)}")
        candidate.interview1At?.let {
            Text("Собеседование 1: ${DateFormats.formatDateTime(it)}")
            if (candidate.interview1Interviewer.isNotBlank()) {
                Text("Собеседующий: ${candidate.interview1Interviewer}, ${candidate.interview1Team}")
            }
        }
        candidate.interview2At?.let {
            Text("Собеседование 2: ${DateFormats.formatDateTime(it)}")
            if (candidate.interview2Interviewer.isNotBlank()) {
                Text("Собеседующий: ${candidate.interview2Interviewer}, ${candidate.interview2Team}")
            }
        }
        if (candidate.interview1Feedback.isNotBlank()) Text("Фидбек 1: ${candidate.interview1Feedback}")
        if (candidate.interview2Feedback.isNotBlank()) Text("Фидбек 2: ${candidate.interview2Feedback}")
        if (candidate.rejectReason.isNotBlank()) Text("Причина: ${candidate.rejectReason}")
        if (candidate.notes.isNotBlank()) Text(candidate.notes)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Следующее действие", style = MaterialTheme.typography.titleMedium)
                Text(next.title)
                Text(next.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row {
            TextButton(onClick = { edit = true }) { Text("Изменить") }
            TextButton(onClick = { changeStatus = true }) { Text("Статус") }
            TextButton(onClick = { confirmDelete = true }) { Text("Удалить") }
        }
        Text("История", style = MaterialTheme.typography.titleMedium)
        history.sortedByDescending { it.at }.forEach { entry ->
            Text(
                "${DateFormats.formatDateTime(entry.at)} · ${entry.message}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (edit) {
        CandidateEditorDialog(
            candidate = candidate,
            onDismiss = { edit = false },
            onSave = { name, grade, date, notes, interview1, interview2, interviewer1, team1, interviewer2, team2 ->
                viewModel.updateCandidateProfile(
                    candidate.id,
                    name,
                    grade,
                    date,
                    notes,
                    interview1,
                    interview2,
                    interviewer1,
                    team1,
                    interviewer2,
                    team2,
                )
                edit = false
            },
        )
    }
    if (changeStatus) {
        StatusChangeDialog(
            candidate = candidate,
            onDismiss = { changeStatus = false },
            onSave = { status, reason, interview1, interview2, interviewer1, team1, interviewer2, team2, feedback ->
                viewModel.changeCandidateStatus(
                    candidate.id,
                    status,
                    reason,
                    interview1,
                    interview2,
                    interviewer1,
                    team1,
                    interviewer2,
                    team2,
                    feedback,
                )
                changeStatus = false
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Удалить кандидата?",
            text = "Карточка ${candidate.fullName} будет удалена.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                viewModel.deleteCandidate(candidate.id)
                confirmDelete = false
                onDeleted()
            },
        )
    }
}

@Composable
private fun SettingsScreen(
    padding: PaddingValues,
    onGuide: () -> Unit,
    onChangelog: () -> Unit,
    onSaveBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Pasa PM ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
        Text("Данные хранятся на этом устройстве и остаются после обновления приложения.")
        Button(onClick = onSaveBackup, modifier = Modifier.fillMaxWidth()) { Text("Сохранить копию базы") }
        Button(onClick = onRestoreBackup, modifier = Modifier.fillMaxWidth()) { Text("Восстановить копию базы") }
        OutlinedButton(onClick = onGuide, modifier = Modifier.fillMaxWidth()) { Text("Руководство") }
        OutlinedButton(onClick = onChangelog, modifier = Modifier.fillMaxWidth()) { Text("Список изменений") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectEditorDialog(
    title: String,
    number: String = "",
    comment: String = "",
    deadlineAt: Long? = null,
    teams: List<Team>,
    allowTeams: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?, List<Long>) -> Unit,
) {
    var numberValue by remember { mutableStateOf(number) }
    var commentValue by remember { mutableStateOf(comment) }
    var deadlineValue by remember { mutableStateOf(deadlineAt?.let(DateFormats::formatDate).orEmpty()) }
    var selectedTeams by remember { mutableStateOf(setOf<Long>()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    numberValue,
                    { numberValue = it },
                    label = { Text("Номер проекта") },
                    singleLine = true,
                )
                OutlinedTextField(
                    deadlineValue,
                    { deadlineValue = it },
                    label = { Text("Дедлайн дд.мм.гггг, необязательно") },
                    singleLine = true,
                )
                if (allowTeams) {
                    Text("Вовлечённые команды", style = MaterialTheme.typography.titleMedium)
                    if (teams.isEmpty()) {
                        Text("Список команд пуст. Добавьте команды на экране «Команды».")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        teams.forEach { team ->
                            FilterChip(
                                selected = team.id in selectedTeams,
                                onClick = {
                                    selectedTeams = if (team.id in selectedTeams) {
                                        selectedTeams - team.id
                                    } else {
                                        selectedTeams + team.id
                                    }
                                },
                                label = { Text(team.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    commentValue,
                    { commentValue = it },
                    label = { Text("Комментарий") },
                    minLines = 3,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = if (deadlineValue.isBlank()) null else DateFormats.parseDeadline(deadlineValue)
                    when {
                        numberValue.isBlank() -> error = "Укажите номер проекта."
                        deadlineValue.isNotBlank() && parsed == null -> error = "Дата дедлайна: дд.мм.гггг"
                        else -> onSave(numberValue, commentValue, parsed, selectedTeams.toList())
                    }
                },
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTeamToProjectDialog(
    teams: List<Team>,
    defaultDeadline: Long?,
    onDismiss: () -> Unit,
    onSave: (Long, Long?) -> Unit,
) {
    var selected by remember { mutableStateOf(teams.firstOrNull()?.id) }
    var deadline by remember { mutableStateOf(defaultDeadline?.let(DateFormats::formatDate).orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Команда для оценки") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (teams.isEmpty()) {
                    Text("Все команды уже добавлены или список команд пуст.")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    teams.forEach { team ->
                        FilterChip(
                            selected = selected == team.id,
                            onClick = { selected = team.id },
                            label = { Text(team.name) },
                        )
                    }
                }
                OutlinedTextField(
                    deadline,
                    { deadline = it },
                    label = { Text("Дедлайн дд.мм.гггг, необязательно") },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val teamId = selected
                    val parsed = if (deadline.isBlank()) null else DateFormats.parseDeadline(deadline)
                    when {
                        teamId == null -> error = "Выберите команду."
                        deadline.isNotBlank() && parsed == null -> error = "Дата дедлайна: дд.мм.гггг"
                        else -> onSave(teamId, parsed)
                    }
                },
            ) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EstimateEditorDialog(
    estimate: TeamEstimate,
    onDismiss: () -> Unit,
    onSave: (TeamEstimateStatus, Long?, EstimateResult?) -> Unit,
    onRemove: () -> Unit,
) {
    var status by remember { mutableStateOf(estimate.status) }
    var deadline by remember { mutableStateOf(estimate.deadlineAt?.let(DateFormats::formatDate).orEmpty()) }
    var hours by remember { mutableStateOf(estimate.result?.hours?.let(::formatPlain).orEmpty()) }
    var sprints by remember { mutableStateOf(estimate.result?.sprints?.let(::formatPlain).orEmpty()) }
    var people by remember { mutableStateOf(estimate.result?.people?.let(::formatPlain).orEmpty()) }
    var comment by remember { mutableStateOf(estimate.result?.comment.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(estimate.teamName) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeamEstimateStatus.entries.forEach { item ->
                        FilterChip(
                            selected = status == item,
                            onClick = { status = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedTextField(deadline, { deadline = it }, label = { Text("Дедлайн дд.мм.гггг, необязательно") })
                OutlinedTextField(hours, { hours = it }, label = { Text("Часы") })
                OutlinedTextField(sprints, { sprints = it }, label = { Text("Спринты") })
                OutlinedTextField(people, { people = it }, label = { Text("Люди") })
                OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedDeadline = if (deadline.isBlank()) null else DateFormats.parseDeadline(deadline)
                    if (deadline.isNotBlank() && parsedDeadline == null) {
                        error = "Дата дедлайна: дд.мм.гггг"
                        return@TextButton
                    }
                    val result = EstimateResult(
                        hours = hours.replace(',', '.').toDoubleOrNull(),
                        sprints = sprints.replace(',', '.').toDoubleOrNull(),
                        people = people.replace(',', '.').toDoubleOrNull(),
                        comment = comment,
                    )
                    onSave(status, parsedDeadline, result)
                },
            ) { Text("Сохранить") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) { Text("Убрать") }
                TextButton(onClick = onDismiss) { Text("Отмена") }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradePicker(
    grade: CandidateGrade,
    onGrade: (CandidateGrade) -> Unit,
) {
    Text("Грейд", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CandidateGrade.entries.forEach { item ->
            FilterChip(
                selected = grade == item,
                onClick = { onGrade(item) },
                label = { Text(item.label) },
            )
        }
    }
}

@Composable
private fun CandidateCreateDialog(
    onDismiss: () -> Unit,
    onSave: (String, CandidateGrade, Long, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var grade by remember { mutableStateOf(CandidateGrade.MIDDLE) }
    var date by remember { mutableStateOf(DateFormats.formatDate(System.currentTimeMillis())) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый кандидат") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("ФИО кандидата") })
                GradePicker(grade) { grade = it }
                OutlinedTextField(date, { date = it }, label = { Text("Дата добавления дд.мм.гггг") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Комментарий") }, minLines = 3)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = DateFormats.parseDate(date)
                    when {
                        name.isBlank() -> error = "Укажите ФИО кандидата."
                        parsed == null -> error = "Дата добавления: дд.мм.гггг"
                        else -> onSave(name, grade, parsed, notes)
                    }
                },
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun CandidateEditorDialog(
    candidate: Candidate,
    onDismiss: () -> Unit,
    onSave: (String, CandidateGrade, Long, String, Long?, Long?, String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(candidate.fullName) }
    var grade by remember { mutableStateOf(candidate.grade) }
    var date by remember { mutableStateOf(DateFormats.formatDate(candidate.resumeReceivedAt)) }
    var notes by remember { mutableStateOf(candidate.notes) }
    var interview1 by remember { mutableStateOf(candidate.interview1At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interview2 by remember { mutableStateOf(candidate.interview2At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interviewer1 by remember { mutableStateOf(candidate.interview1Interviewer) }
    var team1 by remember { mutableStateOf(candidate.interview1Team) }
    var interviewer2 by remember { mutableStateOf(candidate.interview2Interviewer) }
    var team2 by remember { mutableStateOf(candidate.interview2Team) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Данные кандидата") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("ФИО кандидата") })
                GradePicker(grade) { grade = it }
                OutlinedTextField(date, { date = it }, label = { Text("Дата добавления дд.мм.гггг") })
                OutlinedTextField(interview1, { interview1 = it }, label = { Text("Собеседование 1 дд.мм.гггг чч:мм") })
                OutlinedTextField(interviewer1, { interviewer1 = it }, label = { Text("Собеседующий 1") })
                OutlinedTextField(team1, { team1 = it }, label = { Text("Команда собеседующего 1") })
                OutlinedTextField(interview2, { interview2 = it }, label = { Text("Собеседование 2 дд.мм.гггг чч:мм") })
                OutlinedTextField(interviewer2, { interviewer2 = it }, label = { Text("Собеседующий 2") })
                OutlinedTextField(team2, { team2 = it }, label = { Text("Команда собеседующего 2") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Комментарий") }, minLines = 3)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedDate = DateFormats.parseDate(date)
                    val parsed1 = if (interview1.isBlank()) null else DateFormats.parseDateTime(interview1)
                    val parsed2 = if (interview2.isBlank()) null else DateFormats.parseDateTime(interview2)
                    when {
                        name.isBlank() -> error = "Укажите ФИО кандидата."
                        parsedDate == null -> error = "Дата добавления: дд.мм.гггг"
                        interview1.isNotBlank() && parsed1 == null -> error = "Собеседование 1: дд.мм.гггг чч:мм"
                        interview2.isNotBlank() && parsed2 == null -> error = "Собеседование 2: дд.мм.гггг чч:мм"
                        else -> onSave(
                            name,
                            grade,
                            parsedDate,
                            notes,
                            parsed1,
                            parsed2,
                            interviewer1,
                            team1,
                            interviewer2,
                            team2,
                        )
                    }
                },
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusChangeDialog(
    candidate: Candidate,
    onDismiss: () -> Unit,
    onSave: (HiringStatus, String, Long?, Long?, String, String, String, String, String) -> Unit,
) {
    val options = HiringRules.allowedNext(candidate.status)
    var status by remember { mutableStateOf(options.firstOrNull() ?: candidate.status) }
    var reason by remember { mutableStateOf(candidate.rejectReason) }
    var interview1 by remember { mutableStateOf(candidate.interview1At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interview2 by remember { mutableStateOf(candidate.interview2At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interviewer1 by remember { mutableStateOf(candidate.interview1Interviewer) }
    var team1 by remember { mutableStateOf(candidate.interview1Team) }
    var interviewer2 by remember { mutableStateOf(candidate.interview2Interviewer) }
    var team2 by remember { mutableStateOf(candidate.interview2Team) }
    var feedback by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый статус") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (options.isEmpty()) {
                    Text("Для этого статуса следующих шагов нет.")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { item ->
                        FilterChip(
                            selected = status == item,
                            onClick = { status = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                if (status.requiresReason) {
                    OutlinedTextField(reason, { reason = it }, label = { Text("Причина отказа") })
                }
                if (status == HiringStatus.INTERVIEW_1) {
                    OutlinedTextField(interview1, { interview1 = it }, label = { Text("Дата и время дд.мм.гггг чч:мм") })
                    OutlinedTextField(interviewer1, { interviewer1 = it }, label = { Text("ФИО собеседующего") })
                    OutlinedTextField(team1, { team1 = it }, label = { Text("Команда собеседующего") })
                }
                if (status == HiringStatus.INTERVIEW_2) {
                    OutlinedTextField(interview2, { interview2 = it }, label = { Text("Дата и время дд.мм.гггг чч:мм") })
                    OutlinedTextField(interviewer2, { interviewer2 = it }, label = { Text("ФИО собеседующего") })
                    OutlinedTextField(team2, { team2 = it }, label = { Text("Команда собеседующего") })
                }
                if (candidate.status.needsInterviewFeedback && status != HiringStatus.REJECTED) {
                    OutlinedTextField(feedback, { feedback = it }, label = { Text("Фидбек") }, minLines = 3)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed1 = if (interview1.isBlank()) candidate.interview1At else DateFormats.parseDateTime(interview1)
                    val parsed2 = if (interview2.isBlank()) candidate.interview2At else DateFormats.parseDateTime(interview2)
                    when {
                        options.isEmpty() -> error = "Статус менять некуда."
                        status == HiringStatus.INTERVIEW_1 && parsed1 == null ->
                            error = "Укажите дату и время собеседования 1."
                        status == HiringStatus.INTERVIEW_1 && interviewer1.isBlank() ->
                            error = "Укажите ФИО собеседующего."
                        status == HiringStatus.INTERVIEW_1 && team1.isBlank() ->
                            error = "Укажите команду собеседующего."
                        status == HiringStatus.INTERVIEW_2 && parsed2 == null ->
                            error = "Укажите дату и время собеседования 2."
                        status == HiringStatus.INTERVIEW_2 && interviewer2.isBlank() ->
                            error = "Укажите ФИО собеседующего."
                        status == HiringStatus.INTERVIEW_2 && team2.isBlank() ->
                            error = "Укажите команду собеседующего."
                        status.requiresReason && reason.isBlank() ->
                            error = "Укажите причину отказа."
                        candidate.status.needsInterviewFeedback &&
                            status != HiringStatus.REJECTED &&
                            feedback.isBlank() -> error = "Зафиксируйте полученный фидбек."
                        else -> onSave(
                            status,
                            reason,
                            parsed1,
                            parsed2,
                            interviewer1,
                            team1,
                            interviewer2,
                            team2,
                            feedback,
                        )
                    }
                },
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun TextPromptDialog(
    title: String,
    label: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, label = { Text(label) }) },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String = "Удалить",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun DocDialog(
    title: String,
    text: String,
    confirm: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Text(
                text = text,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(confirm) } },
    )
}

private fun formatPlain(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
