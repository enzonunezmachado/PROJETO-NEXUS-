package com.nexus.app.ui.screens.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.PersonalGoalWithDetails
import com.nexus.app.domain.model.ProjectWithProgress
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSelectField
import com.nexus.app.ui.components.NexusSwitch
import com.nexus.app.ui.components.ReminderLeadTimeSelector
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun TaskClassificationFields(
    priority: TaskPriority,
    status: TaskStatus,
    projects: List<ProjectWithProgress>,
    selectedProjectId: String?,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    events: List<EventWithDetails>,
    selectedEventId: String?,
    goals: List<PersonalGoalWithDetails>,
    selectedGoalId: String?,
    onOpenPriorityDialog: () -> Unit,
    onOpenStatusDialog: () -> Unit,
    onOpenProjectDialog: () -> Unit,
    onOpenCategoryDialog: () -> Unit,
    onOpenEventDialog: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenGoalDialog: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val priorityColor = when (priority) {
        TaskPriority.LOW -> palette.textSecondary
        TaskPriority.NORMAL -> palette.textPrimary
        TaskPriority.HIGH -> palette.warning
        TaskPriority.URGENT -> palette.danger
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NexusSelectField(
            label = "Prioridade",
            value = priority.label,
            leadingDotColor = priorityColor,
            onClick = onOpenPriorityDialog,
            modifier = Modifier.weight(1f)
        )
        NexusSelectField(
            label = "Status",
            value = status.label,
            onClick = onOpenStatusDialog,
            modifier = Modifier.weight(1f)
        )
    }

    val selectedProject = projects.firstOrNull { it.project.id == selectedProjectId }?.project
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NexusSelectField(
            label = "Projeto",
            value = selectedProject?.name ?: "Sem projeto",
            leadingDotColor = selectedProject?.colorHex?.let {
                parseHexColorOrDefault(it, palette.highlight)
            },
            onClick = onOpenProjectDialog,
            modifier = Modifier.weight(1f)
        )
        NexusSelectField(
            label = "Categoria",
            value = selectedCategory?.name ?: "Sem categoria",
            leadingDotColor = selectedCategory?.colorHex?.let {
                parseHexColorOrDefault(it, palette.highlight)
            },
            onClick = onOpenCategoryDialog,
            modifier = Modifier.weight(1f)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val evName = events.firstOrNull { it.event.id == selectedEventId }?.event?.name ?: "Sem evento"
        NexusSelectField(
            label = "Evento vinculado",
            value = evName,
            onClick = onOpenEventDialog,
            modifier = Modifier.weight(1f)
        )
        selectedEventId?.let { linkedEventId ->
            TextButton(
                onClick = { onOpenEvent(linkedEventId) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Abrir", color = palette.info)
            }
        }
    }

    if (goals.isNotEmpty()) {
        val goalTitle = goals.firstOrNull { it.goal.id == selectedGoalId }?.goal?.title ?: "Sem objetivo pessoal"
        NexusSelectField(
            label = "Objetivo pessoal",
            value = goalTitle,
            onClick = onOpenGoalDialog
        )
    }
}

@Composable
internal fun TaskWhenAndReminderCard(
    dueDate: LocalDate?,
    hasDueTime: Boolean,
    dueTime: LocalTime,
    reminderMinutesBefore: Int?,
    onClearDate: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onToggleDueTime: (Boolean) -> Unit,
    onOpenTimePicker: () -> Unit,
    onSelectReminderMinutes: (Int?) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Quando", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    text = dueDate?.let { d ->
                        if (hasDueTime) "${DateTimeUtils.formatDate(d)} às $dueTime" else DateTimeUtils.formatDate(d)
                    } ?: "Sem data definida",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dueDate != null) {
                    TextButton(
                        onClick = onClearDate,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Limpar", color = palette.textSecondary)
                    }
                }
                NexusSecondaryButton(
                    text = if (dueDate == null) "Definir" else "Alterar",
                    onClick = onOpenDatePicker
                )
            }
        }

        if (dueDate != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Incluir horário (24h)", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasDueTime) {
                        TextButton(
                            onClick = onOpenTimePicker,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = dueTime.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = palette.info
                            )
                        }
                    }
                    NexusSwitch(
                        checked = hasDueTime,
                        onCheckedChange = onToggleDueTime
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            ReminderLeadTimeSelector(
                selectedMinutes = reminderMinutesBefore,
                onSelectMinutes = onSelectReminderMinutes
            )
        }
    }
}
