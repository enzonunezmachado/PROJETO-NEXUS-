package com.nexus.app.ui

import com.nexus.app.data.ai.AiApiKeyStore
import com.nexus.app.data.ai.NexusAiService
import com.nexus.app.data.ai.SmartInputPlan
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketHistoryRepository
import com.nexus.app.data.market.MarketQuoteRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.MarketAlertCondition
import com.nexus.app.domain.model.MarketAssetCatalog
import com.nexus.app.domain.model.MarketHistoryRange
import com.nexus.app.domain.model.MarketQuoteUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class NexusViewModelMarketAndRoutineCoordinator(
    private val repository: NexusRepository,
    private val aiService: NexusAiService?,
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
            val service = aiService ?: NexusAiService(
                repository = repository,
                keyStore = object : AiApiKeyStore {
                    override fun hasKey(): Boolean = false
                    override fun getKey(): String? = null
                    override fun saveKey(apiKey: String) {}
                    override fun clearKey() {}
                    override fun maskedPreview(): String? = null
                }
            )
            val summary = service.applySmartInputPlan(plan)
            emitMessage(summary.toUserMessage())
        }
    }
}
