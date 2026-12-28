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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import com.pasa.pm.domain.DateFormats
import com.pasa.pm.domain.EstimateResult
import com.pasa.pm.domain.HiringRules
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.HistoryKind
import com.pasa.pm.domain.RequestSource
import com.pasa.pm.domain.ResplanRules
import com.pasa.pm.domain.ResourceProject
import com.pasa.pm.domain.Team
import com.pasa.pm.domain.TeamEstimate
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.TrackerSnapshot

private enum class Tab(val label: String) {
    HOME("Сводка"),
    PROJECTS("Респланы"),
    HIRING("Найм"),
    TEAMS("Команды"),
}

private sealed class Screen {
    data object Tabs : Screen()
    data class Project(val id: Long) : Screen()
    data class Candidate(val id: Long) : Screen()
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
    var tab by remember { mutableStateOf(Tab.HOME) }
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
                                        Tab.HOME -> Icons.Default.Home
                                        Tab.PROJECTS -> Icons.Default.Work
                                        Tab.HIRING -> Icons.Default.Person
                                        Tab.TEAMS -> Icons.Default.Groups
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
                    Tab.HOME -> DashboardScreen(
                        snapshot = snapshot,
                        padding = padding,
                        onOpenProject = { screen = Screen.Project(it) },
                        onOpenCandidate = { screen = Screen.Candidate(it) },
                    )
                    Tab.PROJECTS -> ProjectsScreen(
                        snapshot = snapshot,
                        padding = padding,
                        viewModel = viewModel,
                        onOpen = { screen = Screen.Project(it) },
                    )
                    Tab.HIRING -> HiringScreen(
                        snapshot = snapshot,
                        padding = padding,
                        viewModel = viewModel,
                        onOpen = { screen = Screen.Candidate(it) },
                    )
                    Tab.TEAMS -> TeamsScreen(
                        snapshot = snapshot,
                        padding = padding,
                        viewModel = viewModel,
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
private fun DashboardScreen(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    onOpenProject: (Long) -> Unit,
    onOpenCandidate: (Long) -> Unit,
) {
    val trackerBottlenecks = remember(snapshot) {
        val items = mutableListOf<com.pasa.pm.domain.BottleneckItem>()
        snapshot.projects.forEach { project ->
            ResplanRules.bottleneckReason(project)?.let { reason ->
                items += com.pasa.pm.domain.BottleneckItem(
                    HistoryKind.PROJECT,
                    project.id,
                    "${project.number} · ${project.name}",
                    project.overallStatus.label,
                    reason,
                )
            }
        }
        snapshot.candidates.forEach { candidate ->
            HiringRules.bottleneckReason(candidate)?.let { reason ->
                items += com.pasa.pm.domain.BottleneckItem(
                    HistoryKind.CANDIDATE,
                    candidate.id,
                    candidate.fullName,
                    candidate.status.label,
                    reason,
                )
            }
        }
        items
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Оба процесса в одном месте.", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Text("Респланы: ${snapshot.projects.size}")
            Text("Кандидаты: ${snapshot.candidates.size}")
            Text("Узкие места: ${trackerBottlenecks.size}")
        }
        item { Text("Что сделать дальше", style = MaterialTheme.typography.titleMedium) }
        if (trackerBottlenecks.isEmpty()) {
            item { Text("Сейчас нет заявок и кандидатов, которые ждут ответа или просрочили срок.") }
        }
        items(trackerBottlenecks, key = { "${it.kind}-${it.entityId}" }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (item.kind == HistoryKind.PROJECT) onOpenProject(item.entityId)
                        else onOpenCandidate(item.entityId)
                    },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(item.subtitle)
                    Text(item.reason, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectsScreen(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onOpen: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var onlyBottlenecks by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    val projects = snapshot.projects.filter { project ->
        val matches = query.isBlank() ||
            project.number.contains(query, true) ||
            project.name.contains(query, true)
        matches && (!onlyBottlenecks || project.isBottleneck)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Номер или название") },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = onlyBottlenecks,
                onClick = { onlyBottlenecks = !onlyBottlenecks },
                label = { Text("Узкие места") },
            )
        }
        Button(onClick = { showCreate = true }, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Добавить проект")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(projects, key = { it.id }) { project ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(project.id) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${project.number} · ${project.name}", style = MaterialTheme.typography.titleMedium)
                        Text(project.overallStatus.label)
                        Text("${project.source.label}: ${project.sourceRef.ifBlank { "без ссылки" }}")
                        if (project.hasOverdue) {
                            Text("Есть просроченные команды", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    if (showCreate) {
        ProjectEditorDialog(
            title = "Новый проект",
            onDismiss = { showCreate = false },
            onSave = { number, name, source, sourceRef ->
                viewModel.addProject(number, name, source, sourceRef)
                showCreate = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiringScreen(
    snapshot: TrackerSnapshot,
    padding: PaddingValues,
    viewModel: PmViewModel,
    onOpen: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var onlyBottlenecks by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    val candidates = snapshot.candidates.filter { candidate ->
        val matches = query.isBlank() ||
            candidate.fullName.contains(query, true) ||
            candidate.vacancy.contains(query, true)
        matches && (!onlyBottlenecks || candidate.isBottleneck)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("ФИО или вакансия") },
        )
        FilterChip(
            selected = onlyBottlenecks,
            onClick = { onlyBottlenecks = !onlyBottlenecks },
            label = { Text("Узкие места") },
        )
        Button(onClick = { showCreate = true }, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Добавить кандидата")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(candidates, key = { it.id }) { candidate ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(candidate.id) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(candidate.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(candidate.vacancy.ifBlank { "Вакансия не указана" })
                        Text(candidate.status.label)
                        if (!candidate.platformSynced) {
                            Text("Не обновлено на платформе найма", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    if (showCreate) {
        CandidateCreateDialog(
            onDismiss = { showCreate = false },
            onSave = { name, vacancy, date, lead, url, notes ->
                viewModel.addCandidate(name, vacancy, date, lead, url, notes)
                showCreate = false
            },
        )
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
    ) {
        Text("Команды дают оценку по респланам. Их можно добавить в проект.")
        Button(onClick = { showCreate = true }, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Добавить команду")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(snapshot.teams.sortedBy { it.name.lowercase() }, key = { it.id }) { team ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(team.name, modifier = Modifier.weight(1f))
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
        Text(project.name, style = MaterialTheme.typography.headlineSmall)
        Text("Общий статус: ${project.overallStatus.label}")
        Text("Источник: ${project.source.label}")
        if (project.sourceRef.isNotBlank()) Text(project.sourceRef)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Следующее действие", style = MaterialTheme.typography.titleMedium)
                Text(next.title)
                Text(next.detail)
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
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(estimate.teamName, style = MaterialTheme.typography.titleMedium)
                    Text(estimate.status.label)
                    estimate.deadlineAt?.let { Text("Дедлайн: ${DateFormats.formatDate(it)}") }
                    estimate.result?.summary()?.takeIf { it.isNotBlank() }?.let { Text(it) }
                }
            }
        }
        Text("История", style = MaterialTheme.typography.titleMedium)
        history.sortedByDescending { it.at }.forEach { entry ->
            Text("${DateFormats.formatDateTime(entry.at)} · ${entry.message}")
        }
    }
    if (edit) {
        ProjectEditorDialog(
            title = "Проект",
            number = project.number,
            name = project.name,
            source = project.source,
            sourceRef = project.sourceRef,
            onDismiss = { edit = false },
            onSave = { number, name, source, sourceRef ->
                viewModel.updateProject(project.id, number, name, source, sourceRef)
                edit = false
            },
        )
    }
    if (addTeam) {
        AddTeamToProjectDialog(
            teams = teams.filter { team -> project.estimates.none { it.teamId == team.id } },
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

@OptIn(ExperimentalLayoutApi::class)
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
        Text(candidate.status.label, style = MaterialTheme.typography.headlineSmall)
        Text("Вакансия: ${candidate.vacancy.ifBlank { "не указана" }}")
        Text("Резюме получено: ${DateFormats.formatDate(candidate.resumeReceivedAt)}")
        Text("Тимлид: ${candidate.teamLead.ifBlank { "не указан" }}")
        if (candidate.platformUrl.isNotBlank()) Text("Платформа: ${candidate.platformUrl}")
        candidate.interview1At?.let { Text("Собеседование 1: ${DateFormats.formatDateTime(it)}") }
        candidate.interview2At?.let { Text("Собеседование 2: ${DateFormats.formatDateTime(it)}") }
        if (candidate.rejectReason.isNotBlank()) Text("Причина: ${candidate.rejectReason}")
        if (candidate.notes.isNotBlank()) Text(candidate.notes)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = candidate.platformSynced,
                onCheckedChange = { viewModel.markPlatformSynced(candidate.id, it) },
            )
            Text("Обновлено на платформе найма")
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Следующее действие", style = MaterialTheme.typography.titleMedium)
                Text(next.title)
                Text(next.detail)
            }
        }
        Row {
            TextButton(onClick = { edit = true }) { Text("Изменить") }
            TextButton(onClick = { changeStatus = true }) { Text("Статус") }
            TextButton(onClick = { confirmDelete = true }) { Text("Удалить") }
        }
        Text("История", style = MaterialTheme.typography.titleMedium)
        history.sortedByDescending { it.at }.forEach { entry ->
            Text("${DateFormats.formatDateTime(entry.at)} · ${entry.message}")
        }
    }
    if (edit) {
        CandidateEditorDialog(
            candidate = candidate,
            onDismiss = { edit = false },
            onSave = { name, vacancy, date, lead, url, interview1, interview2, notes ->
                viewModel.updateCandidateProfile(
                    candidate.id,
                    name,
                    vacancy,
                    date,
                    lead,
                    url,
                    interview1,
                    interview2,
                    notes,
                )
                edit = false
            },
        )
    }
    if (changeStatus) {
        StatusChangeDialog(
            candidate = candidate,
            onDismiss = { changeStatus = false },
            onSave = { status, reason, interview1, interview2, synced ->
                viewModel.changeCandidateStatus(candidate.id, status, reason, interview1, interview2, synced)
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Pasa PM ${BuildConfig.VERSION_NAME}")
        Text("Данные хранятся на этом устройстве и остаются после обновления приложения.")
        Button(onClick = onSaveBackup) { Text("Сохранить копию базы") }
        Button(onClick = onRestoreBackup) { Text("Восстановить копию базы") }
        Button(onClick = onGuide) { Text("Руководство") }
        Button(onClick = onChangelog) { Text("Список изменений") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectEditorDialog(
    title: String,
    number: String = "",
    name: String = "",
    source: RequestSource = RequestSource.EMAIL,
    sourceRef: String = "",
    onDismiss: () -> Unit,
    onSave: (String, String, RequestSource, String) -> Unit,
) {
    var numberValue by remember { mutableStateOf(number) }
    var nameValue by remember { mutableStateOf(name) }
    var sourceValue by remember { mutableStateOf(source) }
    var sourceRefValue by remember { mutableStateOf(sourceRef) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(numberValue, { numberValue = it }, label = { Text("Номер проекта") })
                OutlinedTextField(nameValue, { nameValue = it }, label = { Text("Название") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RequestSource.entries.forEach { item ->
                        FilterChip(
                            selected = sourceValue == item,
                            onClick = { sourceValue = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedTextField(
                    sourceRefValue,
                    { sourceRefValue = it },
                    label = { Text("Ссылка или дата источника") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(numberValue, nameValue, sourceValue, sourceRefValue) }) {
                Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun AddTeamToProjectDialog(
    teams: List<Team>,
    onDismiss: () -> Unit,
    onSave: (Long, Long?) -> Unit,
) {
    var selected by remember { mutableStateOf(teams.firstOrNull()?.id) }
    var deadline by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Команда для оценки") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (teams.isEmpty()) {
                    Text("Все команды уже добавлены или список команд пуст.")
                }
                teams.forEach { team ->
                    FilterChip(
                        selected = selected == team.id,
                        onClick = { selected = team.id },
                        label = { Text(team.name) },
                    )
                }
                OutlinedTextField(
                    deadline,
                    { deadline = it },
                    label = { Text("Дедлайн дд.мм.гггг") },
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
                OutlinedTextField(deadline, { deadline = it }, label = { Text("Дедлайн дд.мм.гггг") })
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

@Composable
private fun CandidateCreateDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var vacancy by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(DateFormats.formatDate(System.currentTimeMillis())) }
    var lead by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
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
                OutlinedTextField(name, { name = it }, label = { Text("ФИО") })
                OutlinedTextField(vacancy, { vacancy = it }, label = { Text("Вакансия или проект") })
                OutlinedTextField(date, { date = it }, label = { Text("Дата резюме дд.мм.гггг") })
                OutlinedTextField(lead, { lead = it }, label = { Text("Тимлид") })
                OutlinedTextField(url, { url = it }, label = { Text("Ссылка на платформу найма") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Заметка") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = DateFormats.parseDate(date)
                    if (parsed == null) error = "Дата резюме: дд.мм.гггг"
                    else onSave(name, vacancy, parsed, lead, url, notes)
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
    onSave: (String, String, Long, String, String, Long?, Long?, String) -> Unit,
) {
    var name by remember { mutableStateOf(candidate.fullName) }
    var vacancy by remember { mutableStateOf(candidate.vacancy) }
    var date by remember { mutableStateOf(DateFormats.formatDate(candidate.resumeReceivedAt)) }
    var lead by remember { mutableStateOf(candidate.teamLead) }
    var url by remember { mutableStateOf(candidate.platformUrl) }
    var interview1 by remember { mutableStateOf(candidate.interview1At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interview2 by remember { mutableStateOf(candidate.interview2At?.let(DateFormats::formatDateTime).orEmpty()) }
    var notes by remember { mutableStateOf(candidate.notes) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Данные кандидата") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("ФИО") })
                OutlinedTextField(vacancy, { vacancy = it }, label = { Text("Вакансия или проект") })
                OutlinedTextField(date, { date = it }, label = { Text("Дата резюме дд.мм.гггг") })
                OutlinedTextField(lead, { lead = it }, label = { Text("Тимлид") })
                OutlinedTextField(url, { url = it }, label = { Text("Ссылка на платформу найма") })
                OutlinedTextField(interview1, { interview1 = it }, label = { Text("Собеседование 1 дд.мм.гггг чч:мм") })
                OutlinedTextField(interview2, { interview2 = it }, label = { Text("Собеседование 2 дд.мм.гггг чч:мм") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Заметка") })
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
                        parsedDate == null -> error = "Дата резюме: дд.мм.гггг"
                        interview1.isNotBlank() && parsed1 == null -> error = "Собеседование 1: дд.мм.гггг чч:мм"
                        interview2.isNotBlank() && parsed2 == null -> error = "Собеседование 2: дд.мм.гггг чч:мм"
                        else -> onSave(name, vacancy, parsedDate, lead, url, parsed1, parsed2, notes)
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
    onSave: (HiringStatus, String, Long?, Long?, Boolean) -> Unit,
) {
    val options = HiringRules.allowedNext(candidate.status)
    var status by remember { mutableStateOf(options.firstOrNull() ?: candidate.status) }
    var reason by remember { mutableStateOf(candidate.rejectReason) }
    var interview1 by remember { mutableStateOf(candidate.interview1At?.let(DateFormats::formatDateTime).orEmpty()) }
    var interview2 by remember { mutableStateOf(candidate.interview2At?.let(DateFormats::formatDateTime).orEmpty()) }
    var synced by remember { mutableStateOf(false) }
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
                    OutlinedTextField(reason, { reason = it }, label = { Text("Причина") })
                }
                if (status == HiringStatus.INTERVIEW_1_SCHEDULED) {
                    OutlinedTextField(interview1, { interview1 = it }, label = { Text("Собеседование 1 дд.мм.гггг чч:мм") })
                }
                if (status == HiringStatus.INTERVIEW_2_SCHEDULED) {
                    OutlinedTextField(interview2, { interview2 = it }, label = { Text("Собеседование 2 дд.мм.гггг чч:мм") })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = synced, onCheckedChange = { synced = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Обновлено на платформе найма")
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
                        status == HiringStatus.INTERVIEW_1_SCHEDULED && parsed1 == null ->
                            error = "Укажите дату и время собеседования 1."
                        status == HiringStatus.INTERVIEW_2_SCHEDULED && parsed2 == null ->
                            error = "Укажите дату и время собеседования 2."
                        !synced -> error = "Отметьте, что статус обновлён на платформе найма."
                        else -> onSave(status, reason, parsed1, parsed2, synced)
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
