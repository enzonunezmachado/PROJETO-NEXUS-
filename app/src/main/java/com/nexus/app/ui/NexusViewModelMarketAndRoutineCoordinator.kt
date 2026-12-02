package com.nexus.app.ui

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketHistoryRepository
import com.nexus.app.data.market.MarketQuoteRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.FinancialStatus
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketQuoteUiState
import com.nexus.app.domain.model.TaskPriority
import com.nexus.app.domain.model.TaskRecurrenceDraft
import com.nexus.app.domain.model.TaskRecurrenceFrequency
import com.nexus.app.domain.model.TransactionType
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

internal class NexusViewModelMarketAndRoutineCoordinator(
    private val repository: NexusRepository,
    private val marketQuoteRepository: MarketQuoteRepository?,
    private val marketHistoryRepository: MarketHistoryRepository?,
    private val marketWatchlistRepository: MarketWatchlistRepository?,
    private val marketAlertRepository: MarketAlertRepository?,
    private val marketQuoteStates: StateFlow<Map<String, MarketQuoteUiState>>,
    private val scope: CoroutineScope,
    private val emitMessage: (String) -> Unit
) {
    // --- Rotina e Notificacoes ---

    fun saveRoutineSettings(settings: RoutineAssistantSettingsEntity) {
        scope.launch {
            repository.saveRoutineSettings(settings)
                .onSuccess { emitMessage("Preferências de rotina e notificações salvas") }
                .onFailure { emitMessage(it.message ?: "Erro ao salvar preferências") }
        }
    }

    fun postponeTaskToTomorrow(taskId: String) {
        scope.launch {
            repository.postponeTaskToTomorrow(taskId)
                .onSuccess { emitMessage("Tarefa adiada para amanhã") }
                .onFailure { emitMessage(it.message ?: "Erro ao adiar tarefa") }
        }
    }

    fun postponeTransactionToTomorrow(transactionId: String) {
        scope.launch {
            repository.postponeTransactionToTomorrow(transactionId)
                .onSuccess { emitMessage("Lançamento adiado para amanhã") }
                .onFailure { emitMessage(it.message ?: "Erro ao adiar lançamento") }
        }
    }

    fun markBriefingReviewed(type: BriefingType) {
        scope.launch {
            repository.markBriefingReviewed(type)
                .onSuccess {
                    val label = if (type == BriefingType.MORNING) {
                        "Briefing Diário marcado como revisado"
                    } else {
                        "Revisão Noturna concluída"
                    }
                    emitMessage(label)
                }
                .onFailure { emitMessage(it.message ?: "Erro ao registrar revisão") }
        }
    }

    fun snoozeReminder(reminderId: String, minutes: Int = 15) {
        scope.launch {
            repository.snoozeReminder(reminderId, minutes)
                .onSuccess { emitMessage("Lembrete adiado em $minutes min") }
                .onFailure { emitMessage(it.message ?: "Erro ao adiar lembrete") }
        }
    }

    fun dismissReminder(reminderId: String) {
        scope.launch {
            repository.dismissReminder(reminderId)
                .onSuccess { emitMessage("Lembrete dispensado") }
                .onFailure { emitMessage(it.message ?: "Erro ao dispensar lembrete") }
        }
    }

    fun cancelReminder(reminderId: String) {
        scope.launch {
            repository.cancelReminder(reminderId)
                .onSuccess { emitMessage("Lembrete cancelado") }
                .onFailure { emitMessage(it.message ?: "Erro ao cancelar lembrete") }
        }
    }

    fun sendTestNotification() {
        scope.launch {
            repository.sendTestNotification()
                .onSuccess { shown ->
                    if (shown) {
                        emitMessage("Notificação de teste disparada")
                    } else {
                        emitMessage("Permissão de notificação não concedida no sistema")
                    }
                }
                .onFailure { emitMessage(it.message ?: "Erro ao disparar notificação de teste") }
        }
    }

    fun rescheduleAllReminders() {
        scope.launch {
            repository.rescheduleAllReminders()
                .onSuccess { emitMessage("Todos os lembretes foram reagendados") }
                .onFailure { emitMessage(it.message ?: "Erro ao reagendar lembretes") }
        }
    }

    // --- Mercado ---

    fun refreshUsdBrlQuote(manual: Boolean = true) {
        refreshMarketAsset(MarketAssetCatalog.USD_BRL_CODE, manual = manual)
    }

    fun refreshMarketAsset(assetCode: String, manual: Boolean = true) {
        val repo = marketQuoteRepository ?: return
        scope.launch {
            val state = repo.refreshAsset(assetCode, force = manual)
            if (manual && state.lastRefreshFailed && !state.statusMessage.isNullOrBlank()) {
                emitMessage(state.statusMessage)
            }
        }
    }

    fun refreshAllMarketQuotes(manual: Boolean = true) {
        val repo = marketQuoteRepository ?: return
        scope.launch {
            val states = repo.refreshAll(force = manual)
            if (manual) {
                val failedCount = states.values.count { it.lastRefreshFailed }
                if (failedCount == states.size && states.isNotEmpty()) {
                    val sampleMsg = states.values.firstOrNull { !it.statusMessage.isNullOrBlank() }?.statusMessage
                    if (!sampleMsg.isNullOrBlank()) emitMessage(sampleMsg)
                } else if (failedCount > 0) {
                    emitMessage("Algumas cotações não puderam ser atualizadas — cache preservado")
                }
            }
        }
    }

    fun loadMarketHistory(assetCode: String, range: MarketHistoryRange, manual: Boolean = false) {
        val repo = marketHistoryRepository ?: return
        scope.launch {
            val state = repo.loadHistory(assetCode = assetCode, range = range, force = manual)
            if (manual && state.lastRefreshFailed && !state.statusMessage.isNullOrBlank()) {
                emitMessage(state.statusMessage)
            }
        }
    }

    fun toggleMarketFavorite(assetCode: String) {
        marketWatchlistRepository?.toggleFavorite(assetCode)
    }

    fun createMarketAlert(
        assetCode: String,
        condition: MarketAlertCondition,
        targetPrice: Double,
        isActive: Boolean
    ) {
        val repo = marketAlertRepository ?: return
        val currentQuote = marketQuoteStates.value[assetCode]?.quote
        repo.createAlert(
            assetCode = assetCode,
            condition = condition,
            targetPrice = targetPrice,
            isActive = isActive,
            currentQuote = currentQuote
        ).onSuccess {
            emitMessage(
                if (isActive) {
                    "Alerta criado e aguardando próxima atualização válida"
                } else {
                    "Alerta salvo como pausado"
                }
            )
        }.onFailure {
            emitMessage(it.message ?: "Não foi possível criar o alerta")
        }
    }

    fun updateMarketAlert(
        alertId: String,
        assetCode: String,
        condition: MarketAlertCondition,
        targetPrice: Double,
        isActive: Boolean
    ) {
        val repo = marketAlertRepository ?: return
        val currentQuote = marketQuoteStates.value[assetCode]?.quote
        repo.updateAlert(
            alertId = alertId,
            condition = condition,
            targetPrice = targetPrice,
            isActive = isActive,
            currentQuote = currentQuote
        ).onSuccess { updated ->
            val msg = when {
                !updated.isActive -> "Alerta atualizado e pausado"
                updated.awaitingConditionReset -> "Alerta reativado — aguardando retorno do preço para rearmar"
                else -> "Alerta atualizado"
            }
            emitMessage(msg)
        }.onFailure {
            emitMessage(it.message ?: "Não foi possível atualizar o alerta")
        }
    }

    fun toggleMarketAlertActive(alertId: String, assetCode: String, active: Boolean) {
        val repo = marketAlertRepository ?: return
        val currentQuote = marketQuoteStates.value[assetCode]?.quote
        repo.setAlertActive(
            alertId = alertId,
            active = active,
            currentQuote = currentQuote
        ).onSuccess { updated ->
            val msg = when {
                !updated.isActive -> "Alerta pausado"
                updated.awaitingConditionReset -> "Alerta reativado — aguardando retorno do preço para rearmar"
                else -> "Alerta ativado"
            }
            emitMessage(msg)
        }.onFailure {
            emitMessage(it.message ?: "Não foi possível alterar o alerta")
        }
    }

    fun deleteMarketAlert(alertId: String) {
        val repo = marketAlertRepository ?: return
        if (repo.deleteAlert(alertId)) {
            emitMessage("Alerta excluído")
        }
    }

    // --- Smart Input ---

    fun applySmartInputPlan(plan: SmartInputPlan) {
        scope.launch {
            var savedTasks = 0
            var savedAppointments = 0
            var savedEvents = 0
            var savedTransactions = 0

            plan.tasks.filter { it.selected && it.title.isNotBlank() }.forEach { taskDraft ->
                val date = taskDraft.dueDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val time = taskDraft.dueTime?.let { parseHhMm(it) }
                val dueAt = when {
                    date != null && time != null -> DateTimeUtils.localDateTimeToEpoch(date, time)
                    date != null -> DateTimeUtils.localDateToStartOfDayEpoch(date)
                    else -> null
                }
                val priority = runCatching { TaskPriority.valueOf(taskDraft.priority.uppercase()) }
                    .getOrDefault(TaskPriority.NORMAL)
                val subtasks = taskDraft.subtasks
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { Triple<String?, String, Boolean>(null, it, false) }
                    .takeIf { it.isNotEmpty() }

                repository.saveTask(
                    title = taskDraft.title.trim(),
                    description = taskDraft.description.trim(),
                    priority = priority,
                    dueAt = dueAt,
                    hasDueTime = time != null,
                    subtaskDrafts = subtasks
                ).onSuccess { savedTasks++ }
            }

            plan.appointments.filter { it.selected && it.title.isNotBlank() }.forEach { appt ->
                val date = runCatching { LocalDate.parse(appt.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
                val startTime = parseHhMm(appt.startTime) ?: LocalTime.of(9, 0)
                val endTime = parseHhMm(appt.endTime) ?: startTime.plusHours(1)
                val startAt = DateTimeUtils.localDateTimeToEpoch(date, startTime)
                val endAt = DateTimeUtils.localDateTimeToEpoch(date, endTime)
                    .coerceAtLeast(startAt + 30 * 60 * 1000L)
                val checklist = appt.checklist
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { Triple<String?, String, Boolean>(null, it, false) }
                    .takeIf { it.isNotEmpty() }
                val recDay = appt.recurrenceWeeklyDay?.let {
                    runCatching { DayOfWeek.valueOf(it.uppercase()) }.getOrNull()
                }
                val recurrenceDraft = recDay?.let { day ->
                    TaskRecurrenceDraft(
                        frequency = TaskRecurrenceFrequency.SPECIFIC_WEEKDAYS,
                        weekdaysMask = RecurrenceEngine.weekdayBit(day),
                        startDateIso = date.toString(),
                        templateSubtasks = appt.checklist.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
                    )
                }

                repository.saveAppointment(
                    title = appt.title.trim(),
                    description = appt.description.trim(),
                    startAt = startAt,
                    endAt = endAt,
                    location = appt.location.trim(),
                    recurrenceDraft = recurrenceDraft,
                    checklistDrafts = checklist
                ).onSuccess { savedAppointments++ }
            }

            plan.events.filter { it.selected && it.name.isNotBlank() }.forEach { ev ->
                val date = runCatching { LocalDate.parse(ev.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
                val startTime = parseHhMm(ev.startTime) ?: LocalTime.of(12, 0)
                val endTime = parseHhMm(ev.endTime) ?: startTime.plusHours(2)
                val startAt = DateTimeUtils.localDateTimeToEpoch(date, startTime)
                val endAt = DateTimeUtils.localDateTimeToEpoch(date, endTime)
                    .coerceAtLeast(startAt + 60 * 60 * 1000L)
                val checklist = ev.checklist
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { Triple<String?, String, Boolean>(null, it, false) }
                    .takeIf { it.isNotEmpty() }

                repository.saveEvent(
                    name = ev.name.trim(),
                    description = ev.description.trim(),
                    startAt = startAt,
                    endAt = endAt,
                    locationName = ev.locationName.trim(),
                    city = ev.city.trim(),
                    checklistDrafts = checklist
                ).onSuccess { savedId ->
                    savedEvents++
                    if (!ev.suggestedCoverUri.isNullOrBlank()) {
                        repository.updateEventCover(
                            eventId = savedId,
                            coverUri = ev.suggestedCoverUri,
                            coverTintMonochrome = ev.useMonochromeCover
                        )
                    }
                }
            }

            plan.transactions.filter { it.selected && it.description.isNotBlank() && it.amountCents > 0L }.forEach { tx ->
                val date = runCatching { LocalDate.parse(tx.dateIso) }.getOrElse { DateTimeUtils.todayLocalDate() }
                val occurredAt = DateTimeUtils.localDateTimeToEpoch(date, LocalTime.of(12, 0))
                val txType = if (tx.type.equals("INCOME", ignoreCase = true)) {
                    TransactionType.INCOME
                } else {
                    TransactionType.EXPENSE
                }
                repository.saveTransaction(
                    type = txType,
                    description = tx.description.trim(),
                    amountCents = tx.amountCents,
                    status = FinancialStatus.SETTLED,
                    occurredAt = occurredAt,
                    settledAt = occurredAt
                ).onSuccess { savedTransactions++ }
            }

            val parts = buildList {
                if (savedAppointments > 0) add("$savedAppointments compromisso(s)")
                if (savedEvents > 0) add("$savedEvents evento(s)")
                if (savedTasks > 0) add("$savedTasks tarefa(s)")
                if (savedTransactions > 0) add("$savedTransactions lançamento(s)")
            }
            if (parts.isNotEmpty()) {
                emitMessage("Salvos pela IA: ${parts.joinToString(", ")}")
            } else {
                emitMessage("Nenhum item foi salvo.")
            }
        }
    }

    private fun parseHhMm(raw: String): LocalTime? {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)) }.getOrNull()
    }
}
