package com.nexus.app.ui.screens.editors

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.RecurringEditScope
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.ui.components.ConfirmDiscardChangesDialog
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusDatePickerDialog
import com.nexus.app.ui.components.NexusSecondaryButton
import com.nexus.app.ui.components.NexusSelectionDialog
import com.nexus.app.ui.components.NexusTimePickerDialog
import com.nexus.app.ui.components.ReminderLeadTimeSelector
import com.nexus.app.ui.components.parseHexColorOrDefault
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun AppointmentScheduleCard(
    startDate: LocalDate,
    startTime: LocalTime,
    endDate: LocalDate,
    endTime: LocalTime,
    isAllDay: Boolean,
    reminderMinutesBefore: Int?,
    onPickTarget: (String) -> Unit,
    onSelectReminderMinutes: (Int?) -> Unit
) {
    val palette = LocalNexusPalette.current
    NexusCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Início", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSecondaryButton(
                    text = DateTimeUtils.formatDate(startDate),
                    onClick = { onPickTarget("startDate") }
                )
                if (!isAllDay) {
                    NexusSecondaryButton(
                        text = startTime.toString(),
                        onClick = { onPickTarget("startTime") }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Término", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusSecondaryButton(
                    text = DateTimeUtils.formatDate(endDate),
                    onClick = { onPickTarget("endDate") }
                )
                if (!isAllDay) {
                    NexusSecondaryButton(
                        text = endTime.toString(),
                        onClick = { onPickTarget("endTime") }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        ReminderLeadTimeSelector(
            selectedMinutes = reminderMinutesBefore,
            onSelectMinutes = onSelectReminderMinutes
        )
    }
}

@Composable
internal fun AppointmentExternalLinksRow(
    link: String,
    location: String,
    onError: (String, Throwable) -> Unit
) {
    val context = LocalContext.current
    if (link.isBlank() && location.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (link.isNotBlank()) {
            NexusSecondaryButton(
                text = "Abrir link",
                leadingIcon = Icons.Outlined.OpenInNew,
                onClick = {
                    runCatching {
                        val normalized = if (link.startsWith("http://") || link.startsWith("https://")) {
                            link.trim()
                        } else {
                            "https://${link.trim()}"
                        }
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                    }.onFailure { onError("Link externo", it) }
                }
            )
        }
        if (location.isNotBlank()) {
            NexusSecondaryButton(
                text = "Abrir no Mapa",
                leadingIcon = Icons.Outlined.OpenInNew,
                onClick = {
                    runCatching {
                        val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(location.trim())}")
                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                    }.onFailure { onError("Abrir mapa", it) }
                }
            )
        }
    }
}

@Composable
internal fun AppointmentEditorDialogs(
    existingAppointment: AppointmentEntity?,
    hasActiveRecurrence: Boolean,
    recurrenceFrequency: TaskRecurrenceFrequency?,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    onSelectCategoryId: (String?) -> Unit,
    showCategoryDialog: Boolean,
    onDismissCategoryDialog: () -> Unit,
    events: List<EventWithDetails>,
    selectedEventId: String?,
    onSelectEventId: (String?) -> Unit,
    showEventDialog: Boolean,
    onDismissEventDialog: () -> Unit,
    pickTarget: String?,
    onClearPickTarget: () -> Unit,
    startDate: LocalDate,
    onStartDateSelected: (LocalDate) -> Unit,
    endDate: LocalDate,
    onEndDateSelected: (LocalDate) -> Unit,
    startTime: LocalTime,
    onStartTimeSelected: (LocalTime) -> Unit,
    endTime: LocalTime,
    onEndTimeSelected: (LocalTime) -> Unit,
    showRecStartDatePicker: Boolean,
    onDismissRecStartDatePicker: () -> Unit,
    recurrenceStartDate: LocalDate,
    onRecurrenceStartDateSelected: (LocalDate) -> Unit,
    showRecEndDatePicker: Boolean,
    onDismissRecEndDatePicker: () -> Unit,
    recurrenceEndDate: LocalDate?,
    onRecurrenceEndDateSelected: (LocalDate) -> Unit,
    showDeleteConfirm: Boolean,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: (RecurringEditScope) -> Unit,
    pendingScopeSaveAction: ((RecurringEditScope) -> Unit)?,
    onClearPendingScopeSave: () -> Unit,
    pendingRuleChangeConfirmAction: (() -> Unit)?,
    onClearPendingRuleChange: () -> Unit,
    showDiscardConfirm: Boolean,
    onDismissDiscardConfirm: () -> Unit,
    onConfirmDiscard: () -> Unit
) {
    val palette = LocalNexusPalette.current

    if (showCategoryDialog) {
        NexusSelectionDialog(
            title = "Categoria",
            options = listOf<String?>(null) + categories.map { it.id },
            selected = selectedCategoryId,
            labelOf = { id -> categories.firstOrNull { it.id == id }?.name ?: "Sem categoria" },
            dotColorOf = { id ->
                categories.firstOrNull { it.id == id }?.colorHex?.let {
                    parseHexColorOrDefault(it, palette.highlight)
                }
            },
            onSelect = onSelectCategoryId,
            onDismiss = onDismissCategoryDialog
        )
    }

    if (showEventDialog) {
        NexusSelectionDialog(
            title = "Vincular evento",
            options = listOf<String?>(null) + events.map { it.event.id },
            selected = selectedEventId,
            labelOf = { id -> events.firstOrNull { it.event.id == id }?.event?.name ?: "Sem evento" },
            onSelect = onSelectEventId,
            onDismiss = onDismissEventDialog
        )
    }

    when (pickTarget) {
        "startDate" -> NexusDatePickerDialog(
            initialDate = startDate,
            onDateSelected = onStartDateSelected,
            onDismiss = onClearPickTarget
        )
        "endDate" -> NexusDatePickerDialog(
            initialDate = endDate,
            onDateSelected = onEndDateSelected,
            onDismiss = onClearPickTarget
        )
        "startTime" -> NexusTimePickerDialog(
            initialTime = startTime,
            onTimeSelected = onStartTimeSelected,
            onDismiss = onClearPickTarget
        )
        "endTime" -> NexusTimePickerDialog(
            initialTime = endTime,
            onTimeSelected = onEndTimeSelected,
            onDismiss = onClearPickTarget
        )
    }

    if (showRecStartDatePicker) {
        NexusDatePickerDialog(
            initialDate = recurrenceStartDate,
            onDateSelected = onRecurrenceStartDateSelected,
            onDismiss = onDismissRecStartDatePicker
        )
    }

    if (showRecEndDatePicker) {
        NexusDatePickerDialog(
            initialDate = recurrenceEndDate ?: recurrenceStartDate.plusMonths(1),
            onDateSelected = onRecurrenceEndDateSelected,
            onDismiss = onDismissRecEndDatePicker
        )
    }

    RecurringScopeConfirmDialogs(
        entityTitle = existingAppointment?.title,
        hasActiveRecurrence = hasActiveRecurrence,
        recurrenceFrequency = recurrenceFrequency,
        deleteTitle = "Excluir compromisso?",
        deleteRecurringTitle = "Excluir compromisso recorrente?",
        deleteSingleMessage = existingAppointment?.let {
            "O compromisso \"${it.title}\" será excluído permanentemente."
        }.orEmpty(),
        deleteRecurringMessage = existingAppointment?.let {
            "\"${it.title}\" faz parte de uma série recorrente. Deseja remover apenas esta ocorrência ou encerrar toda a série?"
        }.orEmpty(),
        updateRecurringTitle = "Atualizar compromisso recorrente",
        showDeleteConfirm = showDeleteConfirm,
        onDismissDeleteConfirm = onDismissDeleteConfirm,
        onConfirmDelete = onConfirmDelete,
        pendingScopeSaveAction = pendingScopeSaveAction,
        onClearPendingScopeSave = onClearPendingScopeSave,
        pendingRuleChangeConfirmAction = pendingRuleChangeConfirmAction,
        onClearPendingRuleChange = onClearPendingRuleChange
    )

    if (showDiscardConfirm) {
        ConfirmDiscardChangesDialog(
            onConfirmDiscard = onConfirmDiscard,
            onContinueEditing = onDismissDiscardConfirm
        )
    }
}
