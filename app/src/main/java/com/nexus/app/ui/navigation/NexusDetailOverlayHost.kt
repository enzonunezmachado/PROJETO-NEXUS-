package com.nexus.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.app.domain.model.EventWithDetails
import com.nexus.app.domain.model.TaskWithDetails
import com.nexus.app.domain.model.TransactionWithDetails
import com.nexus.app.ui.NexusViewModel
import com.nexus.app.ui.screens.events.EventFullDetailScreen
import com.nexus.app.ui.screens.finance.TransactionFullDetailScreen
import com.nexus.app.ui.screens.tasks.TaskFullDetailScreen

@Composable
internal fun NexusDetailOverlayHost(
    activeDetail: ActiveDetail,
    allTasks: List<TaskWithDetails>,
    allEvents: List<EventWithDetails>,
    allTransactions: List<TransactionWithDetails>,
    viewModel: NexusViewModel,
    onDismissDetail: () -> Unit,
    onOpenTaskEditor: (String?, String?) -> Unit,
    onOpenEventEditor: (String?) -> Unit,
    onOpenTransactionEditor: (String) -> Unit
) {
    when (val detail = activeDetail) {
        ActiveDetail.None -> Unit
        is ActiveDetail.TaskDetail -> {
            val taskItem = allTasks.firstOrNull { it.task.id == detail.taskId }
            if (taskItem == null) {
                onDismissDetail()
            } else {
                TaskFullDetailScreen(
                    item = taskItem,
                    onBack = onDismissDetail,
                    onToggleComplete = viewModel::toggleTaskCompletion,
                    onUpdateStatus = viewModel::updateTaskStatus,
                    onToggleSubtask = viewModel::toggleSubtask,
                    onEdit = { id -> onOpenTaskEditor(id, null) },
                    onDelete = { id, scope -> viewModel.deleteTask(id, scope) }
                )
            }
        }
        is ActiveDetail.EventDetail -> {
            val eventItem = allEvents.firstOrNull { it.event.id == detail.eventId }
            if (eventItem == null) {
                onDismissDetail()
            } else {
                val eventChecklist by remember(detail.eventId) {
                    viewModel.observeEventChecklist(detail.eventId)
                }.collectAsStateWithLifecycle(initialValue = emptyList())
                EventFullDetailScreen(
                    item = eventItem,
                    checklistItems = eventChecklist,
                    onBack = onDismissDetail,
                    onToggleChecklistItem = viewModel::toggleScheduleChecklistItem,
                    onUpdateCover = viewModel::updateEventCover,
                    onEdit = { id -> onOpenEventEditor(id) },
                    onDelete = { id, scope -> viewModel.deleteEvent(id, scope) }
                )
            }
        }
        is ActiveDetail.TransactionDetail -> {
            val txItem = allTransactions.firstOrNull { it.transaction.id == detail.transactionId }
            if (txItem == null) {
                onDismissDetail()
            } else {
                TransactionFullDetailScreen(
                    item = txItem,
                    onBack = onDismissDetail,
                    onToggleSettle = viewModel::settleTransaction,
                    onEdit = { id ->
                        onDismissDetail()
                        onOpenTransactionEditor(id)
                    },
                    onDelete = { id ->
                        onDismissDetail()
                        viewModel.deleteTransaction(id)
                    }
                )
            }
        }
    }
}
