package com.nexus.app.ui.screens.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.EventLifecycleStatus
import com.nexus.app.domain.model.PaymentMethod
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TicketStatus
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.domain.rules.ReminderRules
import com.nexus.app.ui.components.NexusCard
import com.nexus.app.ui.components.NexusGlassPill
import com.nexus.app.ui.components.ReminderLeadTimeSelector
import com.nexus.app.ui.theme.LocalNexusPalette
import java.time.LocalDate
import java.time.LocalTime

internal data class EventEditorInitialState(
    val startDate: LocalDate,
    val startTime: LocalTime,
    val endDate: LocalDate,
    val endTime: LocalTime,
    val ticketPrice: String,
    val ticketQty: String,
    val ticketFees: String,
    val ticketDueDate: LocalDate?,
    val installments: String,
    val reminderMinutes: Int?,
    val name: String,
    val description: String,
    val categoryId: String?,
    val isAllDay: Boolean,
    val officialLink: String,
    val ticketLink: String,
    val locationName: String,
    val address: String,
    val city: String,
    val state: String,
    val notes: String,
    val eventStatus: EventLifecycleStatus,
    val ticketStatus: TicketStatus,
    val paymentMethod: PaymentMethod,
    val creditCardId: String?,
    val recFrequency: TaskRecurrenceFrequency?,
    val customIntervalText: String,
    val weekdaysMask: Int,
    val recStartDate: LocalDate,
    val recEndDate: LocalDate?,
    val maxOccurrencesText: String,
    val recEndMode: String,
    val hasActiveRecurrence: Boolean
)

internal fun buildEventEditorInitialState(
    ev: EventEntity?,
    activeRecurrence: TaskRecurrenceEntity?,
    existingReminder: ReminderEntity?
): EventEditorInitialState {
    val today = DateTimeUtils.todayLocalDate()
    val initialStartDate = ev?.let { DateTimeUtils.toLocalDate(it.startAt) } ?: today
    val initialRecStartDate = RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.startDateIso)
        ?: initialStartDate
    val initialRecEndDate = RecurrenceEngine.parseLocalDateOrNull(activeRecurrence?.endDateIso)
    val initialRecEndMode = when {
        initialRecEndDate != null -> "DATE"
        activeRecurrence?.maxOccurrences != null && activeRecurrence.maxOccurrences > 0 -> "COUNT"
        else -> "NONE"
    }
    return EventEditorInitialState(
        startDate = initialStartDate,
        startTime = ev?.let { DateTimeUtils.epochToLocalTime(it.startAt) } ?: LocalTime.of(19, 0),
        endDate = ev?.let { DateTimeUtils.toLocalDate(it.endAt) } ?: today,
        endTime = ev?.let { DateTimeUtils.epochToLocalTime(it.endAt) } ?: LocalTime.of(21, 0),
        ticketPrice = ev?.let { DateTimeUtils.centsToInputString(it.ticketPriceCents) } ?: "",
        ticketQty = (ev?.ticketQuantity ?: 1).toString(),
        ticketFees = ev?.let { DateTimeUtils.centsToInputString(it.ticketFeesCents) } ?: "",
        ticketDueDate = ev?.ticketDueDate?.let { DateTimeUtils.toLocalDate(it) },
        installments = (ev?.installmentsCount ?: 1).toString(),
        reminderMinutes = ReminderRules.resolveEditorReminderMinutes(existingReminder),
        name = ev?.name ?: "",
        description = ev?.description ?: "",
        categoryId = ev?.categoryId,
        isAllDay = ev?.isAllDay ?: false,
        officialLink = ev?.officialLink ?: "",
        ticketLink = ev?.ticketLink ?: "",
        locationName = ev?.locationName ?: "",
        address = ev?.address ?: "",
        city = ev?.city ?: "",
        state = ev?.state ?: "",
        notes = ev?.notes ?: "",
        eventStatus = ev?.eventStatus ?: EventLifecycleStatus.PLANNED,
        ticketStatus = ev?.ticketStatus ?: TicketStatus.FREE,
        paymentMethod = ev?.paymentMethod ?: PaymentMethod.PIX,
        creditCardId = ev?.creditCardId,
        recFrequency = activeRecurrence?.frequency,
        customIntervalText = (activeRecurrence?.customIntervalDays?.coerceAtLeast(1) ?: 2).toString(),
        weekdaysMask = activeRecurrence?.weekdaysMask ?: 0,
        recStartDate = initialRecStartDate,
        recEndDate = initialRecEndDate,
        maxOccurrencesText = activeRecurrence?.maxOccurrences?.takeIf { it > 0 }?.toString() ?: "",
        recEndMode = initialRecEndMode,
        hasActiveRecurrence = activeRecurrence != null
    )
}

@Composable
internal fun EventEditorScheduleCard(
    startDate: LocalDate,
    startTime: LocalTime,
    endDate: LocalDate,
    endTime: LocalTime,
    isAllDay: Boolean,
    reminderMinutesBefore: Int?,
    onPickStartDate: () -> Unit,
    onPickStartTime: () -> Unit,
    onPickEndDate: () -> Unit,
    onPickEndTime: () -> Unit,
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
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onPickStartDate
                ) {
                    Text(
                        text = DateTimeUtils.formatDate(startDate),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }
                if (!isAllDay) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = onPickStartTime
                    ) {
                        Text(
                            text = startTime.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary
                        )
                    }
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
                NexusGlassPill(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onPickEndDate
                ) {
                    Text(
                        text = DateTimeUtils.formatDate(endDate),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }
                if (!isAllDay) {
                    NexusGlassPill(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = onPickEndTime
                    ) {
                        Text(
                            text = endTime.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary
                        )
                    }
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
