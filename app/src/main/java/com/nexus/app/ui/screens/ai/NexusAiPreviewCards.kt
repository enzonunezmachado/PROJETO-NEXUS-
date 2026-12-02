package com.nexus.app.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.SmartAppointmentDraft
import com.nexus.app.data.ai.SmartTaskDraft
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.NexusGlassSurface
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate

@Composable
internal fun AiPreviewSectionHeader(title: String, count: Int) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textSecondary
        )
    }
}

@Composable
internal fun AiTaskPreviewCard(
    draft: SmartTaskDraft,
    onUpdate: (SmartTaskDraft) -> Unit
) {
    val palette = LocalNexusPalette.current
    var editing by remember(draft.id) { mutableStateOf(false) }
    val priority = TaskPriority.fromStringOrDefault(draft.priority)

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectToggleButton(
                selected = draft.selected,
                onClick = { onUpdate(draft.copy(selected = !draft.selected)) }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draft.selected) palette.textPrimary else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add("Prioridade: ${priority.label}")
                    draft.dueDateIso?.let { iso ->
                        val dateLabel = formatIsoDateShort(iso)
                        add(if (!draft.dueTime.isNullOrBlank()) "$dateLabel · ${draft.dueTime}" else dateLabel)
                    }
                    if (draft.categoryName.isNotBlank()) add(draft.categoryName)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = { editing = !editing },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar tarefa",
                    tint = if (editing) palette.accentNeon else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (draft.subtasks.isNotEmpty() && !editing) {
            Spacer(modifier = Modifier.height(6.dp))
            draft.subtasks.forEach { sub ->
                Text(
                    text = "• $sub",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(start = 34.dp, top = 2.dp)
                )
            }
        }

        if (editing) {
            Spacer(modifier = Modifier.height(8.dp))
            AiCompactField(
                value = draft.title,
                onValueChange = { onUpdate(draft.copy(title = it)) },
                label = "Título"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskPriority.entries.forEach { p ->
                    val isSelected = p == priority
                    NexusGlassPill(
                        selected = isSelected,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        onClick = { onUpdate(draft.copy(priority = p.name)) }
                    ) {
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) palette.background else palette.textPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.subtasks.joinToString("\n"),
                onValueChange = { text ->
                    val list = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    onUpdate(draft.copy(subtasks = list))
                },
                label = "Subtarefas (uma por linha)",
                singleLine = false
            )
        }
    }
}

@Composable
internal fun AiAppointmentPreviewCard(
    draft: SmartAppointmentDraft,
    onUpdate: (SmartAppointmentDraft) -> Unit
) {
    val palette = LocalNexusPalette.current
    var editing by remember(draft.id) { mutableStateOf(false) }

    NexusGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectToggleButton(
                selected = draft.selected,
                onClick = { onUpdate(draft.copy(selected = !draft.selected)) }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (draft.selected) palette.textPrimary else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add("${formatIsoDateShort(draft.dateIso)} · ${draft.startTime}–${draft.endTime}")
                    if (draft.categoryName.isNotBlank()) add(draft.categoryName)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = { editing = !editing },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar compromisso",
                    tint = if (editing) palette.accentNeon else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (!editing) {
            if (!draft.recurrenceWeeklyDay.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.padding(start = 34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Repeat,
                        contentDescription = null,
                        tint = palette.accentNeon,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Recorrente semanal (${weekdayPtLabel(draft.recurrenceWeeklyDay)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentNeon
                    )
                }
            }
            if (draft.location.isNotBlank()) {
                InlineMetaRow(icon = Icons.Outlined.Place, text = draft.location)
            }
            if (draft.link.isNotBlank()) {
                InlineMetaRow(icon = Icons.Outlined.Link, text = draft.link)
            }
            if (draft.checklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                draft.checklist.forEach { item ->
                    Text(
                        text = "☐ $item",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(start = 34.dp, top = 2.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            AiCompactField(
                value = draft.title,
                onValueChange = { onUpdate(draft.copy(title = it)) },
                label = "Título"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiCompactField(
                    value = draft.dateIso,
                    onValueChange = { onUpdate(draft.copy(dateIso = it)) },
                    label = "Data (AAAA-MM-DD)",
                    modifier = Modifier.weight(1.3f)
                )
                AiCompactField(
                    value = draft.startTime,
                    onValueChange = { onUpdate(draft.copy(startTime = it)) },
                    label = "Início",
                    modifier = Modifier.weight(0.85f)
                )
                AiCompactField(
                    value = draft.endTime,
                    onValueChange = { onUpdate(draft.copy(endTime = it)) },
                    label = "Fim",
                    modifier = Modifier.weight(0.85f)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.location,
                onValueChange = { onUpdate(draft.copy(location = it)) },
                label = "Local / Endereço"
            )
            Spacer(modifier = Modifier.height(6.dp))
            AiCompactField(
                value = draft.link,
                onValueChange = { onUpdate(draft.copy(link = it)) },
                label = "Link (Google Maps ou reunião)"
            )
        }
    }
}

@Composable
internal fun SelectToggleButton(selected: Boolean, onClick: () -> Unit) {
    val palette = LocalNexusPalette.current
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(28.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (selected) "Selecionado" else "Desmarcado",
            tint = if (selected) palette.positive else palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun InlineMetaRow(icon: ImageVector, text: String) {
    val palette = LocalNexusPalette.current
    Row(
        modifier = Modifier.padding(start = 34.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun AiCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    singleLine: Boolean = true
) {
    val palette = LocalNexusPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.highlight.copy(alpha = 0.65f),
            unfocusedBorderColor = palette.border,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
        ),
        modifier = modifier
    )
}

internal fun formatIsoDateShort(iso: String): String =
    runCatching { DateTimeUtils.formatDate(LocalDate.parse(iso)) }.getOrDefault(iso)

internal fun weekdayPtLabel(enumName: String): String = when (enumName.uppercase()) {
    "MONDAY" -> "Segunda"
    "TUESDAY" -> "Terça"
    "WEDNESDAY" -> "Quarta"
    "THURSDAY" -> "Quinta"
    "FRIDAY" -> "Sexta"
    "SATURDAY" -> "Sábado"
    "SUNDAY" -> "Domingo"
    else -> enumName
}
