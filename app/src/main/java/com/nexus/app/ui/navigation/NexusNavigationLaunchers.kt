package com.nexus.app.ui.navigation

import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.AgendaItem
import com.nexus.app.domain.model.CreditCardWithStatement
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.rules.RecurrenceEngine
import com.nexus.app.ui.NexusViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun buildVirtualRecurringEvents(
    allAgendaItems: List<AgendaItem>,
    cardsWithStatements: List<CreditCardWithStatement>
): List<EventWithDetails> = allAgendaItems
    .filterIsInstance<AgendaItem.EventItem>()
    .filter { it.isVirtualRecurrence }
    .distinctBy { it.event.id }
    .map { item ->
        EventWithDetails(
            event = item.event,
            category = item.category,
            creditCard = item.event.creditCardId?.let { cardId ->
                cardsWithStatements.firstOrNull { it.card.id == cardId }?.card
            },
            linkedTasks = emptyList(),
            linkedTransactions = emptyList()
        )
    }

internal fun launchTaskDetail(
    taskId: String,
    viewModel: NexusViewModel,
    onOpenDetail: (ActiveDetail) -> Unit
) {
    val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(taskId)
    if (virtualPair != null) {
        viewModel.openOrMaterializeRecurringOccurrence(
            recurrenceId = virtualPair.first,
            occurrenceDateIso = virtualPair.second
        ) { materializedId ->
            onOpenDetail(ActiveDetail.TaskDetail(materializedId))
        }
    } else {
        onOpenDetail(ActiveDetail.TaskDetail(taskId))
    }
}

internal fun launchEventDetail(
    eventId: String,
    viewModel: NexusViewModel,
    onOpenDetail: (ActiveDetail) -> Unit
) {
    val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
    if (virtualPair != null) {
        viewModel.openOrMaterializeRecurringEventOccurrence(
            recurrenceId = virtualPair.first,
            occurrenceDateIso = virtualPair.second
        ) { materializedId ->
            onOpenDetail(ActiveDetail.EventDetail(materializedId))
        }
    } else {
        onOpenDetail(ActiveDetail.EventDetail(eventId))
    }
}

internal fun launchTaskEditor(
    taskId: String?,
    initialEventId: String?,
    viewModel: NexusViewModel,
    onOpenEditor: (ActiveEditor) -> Unit
) {
    if (taskId == null) {
        onOpenEditor(ActiveEditor.TaskEditor(null, initialEventId))
        return
    }
    val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(taskId)
    if (virtualPair != null) {
        viewModel.openOrMaterializeRecurringOccurrence(
            recurrenceId = virtualPair.first,
            occurrenceDateIso = virtualPair.second
        ) { materializedId ->
            onOpenEditor(ActiveEditor.TaskEditor(materializedId, initialEventId))
        }
    } else {
        onOpenEditor(ActiveEditor.TaskEditor(taskId, initialEventId))
    }
}

internal fun launchAppointmentEditor(
    apptId: String?,
    viewModel: NexusViewModel,
    repository: NexusRepository,
    scope: CoroutineScope,
    onLoaded: (AppointmentEntity?, TaskRecurrenceEntity?, ActiveEditor) -> Unit
) {
    if (apptId == null) {
        onLoaded(null, null, ActiveEditor.AppointmentEditor(null))
        return
    }
    val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(apptId)
    if (virtualPair != null) {
        viewModel.openOrMaterializeRecurringAppointmentOccurrence(
            recurrenceId = virtualPair.first,
            occurrenceDateIso = virtualPair.second
        ) { materializedId ->
            scope.launch {
                val loaded = repository.getAppointmentById(materializedId)
                val recurrence = (loaded?.recurrenceId ?: virtualPair.first)
                    .let { repository.getTaskRecurrenceById(it) }
                onLoaded(loaded, recurrence, ActiveEditor.AppointmentEditor(materializedId))
            }
        }
    } else {
        scope.launch {
            val loaded = repository.getAppointmentById(apptId)
            val recurrence = loaded?.recurrenceId?.let { repository.getTaskRecurrenceById(it) }
            onLoaded(loaded, recurrence, ActiveEditor.AppointmentEditor(apptId))
        }
    }
}

internal fun launchEventEditor(
    eventId: String?,
    viewModel: NexusViewModel,
    repository: NexusRepository,
    scope: CoroutineScope,
    onLoaded: (EventEntity?, TaskRecurrenceEntity?, ActiveEditor) -> Unit
) {
    if (eventId == null) {
        onLoaded(null, null, ActiveEditor.EventEditor(null))
        return
    }
    val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
    if (virtualPair != null) {
        viewModel.openOrMaterializeRecurringEventOccurrence(
            recurrenceId = virtualPair.first,
            occurrenceDateIso = virtualPair.second
        ) { materializedId ->
            scope.launch {
                val loaded = repository.getEventById(materializedId)
                val recurrence = (loaded?.recurrenceId ?: virtualPair.first)
                    .let { repository.getTaskRecurrenceById(it) }
                onLoaded(loaded, recurrence, ActiveEditor.EventEditor(materializedId))
            }
        }
    } else {
        scope.launch {
            val loaded = repository.getEventById(eventId)
            val recurrence = loaded?.recurrenceId?.let { repository.getTaskRecurrenceById(it) }
            onLoaded(loaded, recurrence, ActiveEditor.EventEditor(eventId))
        }
    }
}
