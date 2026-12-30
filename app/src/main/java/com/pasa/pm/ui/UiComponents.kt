package com.pasa.pm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pasa.pm.domain.HiringStatus
import com.pasa.pm.domain.ProjectEstimateStatus
import com.pasa.pm.domain.TeamEstimateStatus
import com.pasa.pm.domain.UrgentItem
import com.pasa.pm.domain.UrgentKind
import com.pasa.pm.ui.theme.HeroDark
import com.pasa.pm.ui.theme.Lime

enum class StatusTone {
    OVERDUE,
    URGENT,
    WAITING,
    PROGRESS,
    DONE,
    NEUTRAL,
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x14000000), spotColor = Color(0x1A000000))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        content()
    }
}

@Composable
fun StatusChip(text: String, tone: StatusTone) {
    val colors = toneColors(tone)
    Text(
        text = text,
        color = colors.second,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.first)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun UrgentBlock(
    items: List<UrgentItem>,
    actionLabel: String = "Открыть",
    onOpen: (UrgentItem) -> Unit,
) {
    AppCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.PriorityHigh, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("Срочные дела", style = MaterialTheme.typography.titleLarge)
            }
            if (items.isEmpty()) {
                Text(
                    "Сейчас нет задач, которые требуют немедленного внимания.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                items.forEach { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = when (item.urgentKind) {
                                    UrgentKind.OVERDUE -> Icons.Default.Warning
                                    UrgentKind.REMINDER, UrgentKind.FEEDBACK, UrgentKind.PLATFORM, UrgentKind.WAITING ->
                                        Icons.Default.Schedule
                                },
                                contentDescription = null,
                                tint = when (item.urgentKind) {
                                    UrgentKind.OVERDUE -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.tertiary
                                },
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                StatusChip(
                                    text = when (item.urgentKind) {
                                        UrgentKind.OVERDUE -> "Просрочено"
                                        UrgentKind.REMINDER -> "Срочно"
                                        UrgentKind.FEEDBACK -> "Ожидание"
                                        UrgentKind.PLATFORM -> "Срочно"
                                        UrgentKind.WAITING -> "Ожидание"
                                    },
                                    tone = when (item.urgentKind) {
                                        UrgentKind.OVERDUE -> StatusTone.OVERDUE
                                        UrgentKind.REMINDER, UrgentKind.PLATFORM -> StatusTone.URGENT
                                        UrgentKind.FEEDBACK, UrgentKind.WAITING -> StatusTone.WAITING
                                    },
                                )
                                Text(item.reason, style = MaterialTheme.typography.bodyMedium)
                            }
                            TextButton(onClick = { onOpen(item) }) { Text(actionLabel) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Card(
        modifier = modifier.shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (accent) HeroDark else MaterialTheme.colorScheme.surface,
            contentColor = if (accent) Color.White else MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (accent) Color(0xFFD0D0D0) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DaysBadge(daysLeft: Long, hint: String) {
    val overdue = daysLeft < 0
    val bg = if (overdue) MaterialTheme.colorScheme.errorContainer else Lime
    val fg = if (overdue) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF161616)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(hint, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun TimelineDot(active: Boolean) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (active) Lime else MaterialTheme.colorScheme.outline),
    )
}

fun teamStatusTone(status: TeamEstimateStatus): StatusTone = when (status) {
    TeamEstimateStatus.OVERDUE -> StatusTone.OVERDUE
    TeamEstimateStatus.REQUEST_SENT -> StatusTone.WAITING
    TeamEstimateStatus.IN_PROGRESS -> StatusTone.PROGRESS
    TeamEstimateStatus.RECEIVED, TeamEstimateStatus.NOT_NEEDED -> StatusTone.DONE
}

fun projectStatusTone(status: ProjectEstimateStatus, hasOverdue: Boolean): StatusTone = when {
    hasOverdue -> StatusTone.OVERDUE
    status == ProjectEstimateStatus.COMPLETE -> StatusTone.DONE
    status == ProjectEstimateStatus.NO_TEAMS -> StatusTone.NEUTRAL
    else -> StatusTone.WAITING
}

fun hiringStatusTone(status: HiringStatus, platformSynced: Boolean): StatusTone = when {
    !platformSynced -> StatusTone.URGENT
    status.needsInterviewFeedback -> StatusTone.WAITING
    status.isWaiting -> StatusTone.WAITING
    status.isRejected -> StatusTone.OVERDUE
    status == HiringStatus.HIRED -> StatusTone.DONE
    else -> StatusTone.PROGRESS
}

@Composable
fun PlatformSyncBadge() {
    StatusChip("Необходимо обновить на платформе найма", StatusTone.URGENT)
}

@Composable
private fun toneColors(tone: StatusTone): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        StatusTone.OVERDUE -> scheme.errorContainer to scheme.onErrorContainer
        StatusTone.URGENT -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        StatusTone.WAITING -> scheme.secondaryContainer to scheme.onSecondaryContainer
        StatusTone.PROGRESS -> scheme.primaryContainer to scheme.onPrimaryContainer
        StatusTone.DONE -> scheme.primaryContainer to scheme.onPrimaryContainer
        StatusTone.NEUTRAL -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
}
