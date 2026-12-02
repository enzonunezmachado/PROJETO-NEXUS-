package com.nexus.app.ui

import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.data.backup.BackupValidationResult
import com.nexus.app.data.inbox.InboxConnectionTestResult
import com.nexus.app.data.inbox.InboxRepository
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketHistoryRepository
import com.nexus.app.data.market.MarketQuoteRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.FactoryResetExternalState
import com.nexus.app.domain.model.FactoryResetSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class NexusViewModelBackupAndInboxCoordinator(
    private val repository: NexusRepository,
    private val marketQuoteRepository: MarketQuoteRepository?,
    private val marketHistoryRepository: MarketHistoryRepository?,
    private val marketWatchlistRepository: MarketWatchlistRepository?,
    private val marketAlertRepository: MarketAlertRepository?,
    private val inboxRepository: InboxRepository?,
    private val scope: CoroutineScope,
    private val emitMessage: (String) -> Unit
) {
    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _factoryResetState = MutableStateFlow(FactoryResetUiState())
    val factoryResetState: StateFlow<FactoryResetUiState> = _factoryResetState.asStateFlow()

    suspend fun generateBackupJson(): Result<String> {
        _backupState.value = _backupState.value.copy(isBusy = true)
        val result = repository.exportBackupJson()
        _backupState.value = _backupState.value.copy(isBusy = false)
        result.onFailure { emitMessage("Falha ao gerar backup: ${it.message}") }
        return result
    }

    suspend fun generateFinancialCsv(): Result<String> = repository.exportFinancialCsv()

    fun notifyBackupExported() {
        emitMessage("Backup exportado com sucesso")
    }

    fun notifyCsvExported() {
        emitMessage("CSV financeiro exportado com sucesso")
    }

    fun setBackupImportMode(mode: BackupImportMode) {
        _backupState.value = _backupState.value.copy(selectedMode = mode)
    }

    fun inspectBackupJson(
        rawJson: String,
        mode: BackupImportMode = _backupState.value.selectedMode
    ) {
        when (val result = repository.validateBackupJson(rawJson)) {
            is BackupValidationResult.Valid -> {
                if (mode == BackupImportMode.INCREMENTAL_MERGE) {
                    val compatError = repository.validateBackupForMerge(result.preview.payload)
                    if (compatError != null) {
                        _backupState.value = BackupUiState(
                            selectedMode = BackupImportMode.INCREMENTAL_MERGE,
                            pendingPreview = result.preview,
                            mergeCompatibilityError = compatError
                        )
                        return
                    }
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.INCREMENTAL_MERGE,
                        pendingPreview = result.preview,
                        isPreparingPreview = true
                    )
                    scope.launch {
                        repository.previewBackupMerge(result.preview.payload)
                            .onSuccess { dryRunSummary ->
                                _backupState.value = _backupState.value.copy(
                                    pendingMergePlan = dryRunSummary,
                                    isPreparingPreview = false
                                )
                            }
                            .onFailure { err ->
                                _backupState.value = BackupUiState(
                                    selectedMode = BackupImportMode.INCREMENTAL_MERGE,
                                    validationError = "Não foi possível analisar a prévia da mesclagem: ${err.message}"
                                )
                            }
                    }
                } else {
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.FULL_RESTORE,
                        pendingPreview = result.preview
                    )
                }
            }
            is BackupValidationResult.Invalid -> {
                _backupState.value = BackupUiState(
                    selectedMode = mode,
                    validationError = result.userMessage
                )
            }
        }
    }

    fun confirmRestoreBackup() {
        val current = _backupState.value
        if (current.selectedMode != BackupImportMode.FULL_RESTORE) return
        val preview = current.pendingPreview ?: return
        scope.launch {
            _backupState.value = _backupState.value.copy(isBusy = true)
            repository.restoreBackupAtomically(preview.payload)
                .onSuccess { summary ->
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.FULL_RESTORE,
                        lastRestoreSummary = summary
                    )
                    emitMessage("Restauração concluída: ${summary.totalRestored} registros")
                }
                .onFailure { err ->
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.FULL_RESTORE,
                        validationError = "Falha na restauração (dados atuais preservados): ${err.message}"
                    )
                }
        }
    }

    fun confirmMergeBackup() {
        val current = _backupState.value
        if (current.selectedMode != BackupImportMode.INCREMENTAL_MERGE) return
        val preview = current.pendingPreview ?: return
        val compatError = repository.validateBackupForMerge(preview.payload)
        if (compatError != null) {
            _backupState.value = _backupState.value.copy(
                mergeCompatibilityError = compatError,
                validationError = compatError
            )
            return
        }
        scope.launch {
            _backupState.value = _backupState.value.copy(isBusy = true)
            repository.mergeBackupAtomically(preview.payload)
                .onSuccess { summary ->
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.INCREMENTAL_MERGE,
                        lastMergeSummary = summary
                    )
                    emitMessage(
                        "Mesclagem concluída: ${summary.totalInserted} adicionado(s), " +
                            "${summary.totalAlreadyExisting} já existente(s), " +
                            "${summary.totalConflicts} conflito(s)"
                    )
                }
                .onFailure { err ->
                    _backupState.value = BackupUiState(
                        selectedMode = BackupImportMode.INCREMENTAL_MERGE,
                        validationError = "Falha na mesclagem (dados atuais preservados): ${err.message}"
                    )
                }
        }
    }

    fun dismissBackupDialogs() {
        _backupState.value = _backupState.value.copy(
            pendingPreview = null,
            pendingMergePlan = null,
            isPreparingPreview = false,
            mergeCompatibilityError = null,
            validationError = null
        )
    }

    fun clearErrorLogs() {
        scope.launch {
            repository.clearErrorLogs()
                .onSuccess { emitMessage("Histórico de erros limpo") }
        }
    }

    fun logUiError(source: String, throwable: Throwable) {
        scope.launch {
            repository.logError(source, throwable)
            emitMessage("Erro registrado em Diagnóstico")
        }
    }

    fun triggerFactoryReset() {
        if (_factoryResetState.value.isResetting) return
        scope.launch {
            _factoryResetState.value = FactoryResetUiState(isResetting = true)
            val executeReset: suspend () -> Result<FactoryResetSummary> = {
                repository.restoreFactoryDatabase {
                    val clearedFavs = marketWatchlistRepository?.clearAllLocalData() ?: 0
                    val clearedAlerts = marketAlertRepository?.clearAllLocalData() ?: 0
                    marketQuoteRepository?.clearAllLocalData()
                    marketHistoryRepository?.clearAllLocalData()
                    val inboxCleared = inboxRepository?.resetLocalTrackingStateUnlocked() ?: false
                    FactoryResetExternalState(
                        clearedMarketFavoritesCount = clearedFavs,
                        clearedMarketAlertsCount = clearedAlerts,
                        marketCachesCleared = (marketQuoteRepository != null || marketHistoryRepository != null),
                        inboxTrackingCleared = inboxCleared,
                        preservedCredentials = inboxRepository?.hasSavedToken?.value ?: false,
                        preservedInboxConfig = inboxRepository?.config?.value?.isConfigured ?: false
                    )
                }
            }
            val result = inboxRepository?.withExclusiveOperationLock { executeReset() } ?: executeReset()
            result.onSuccess { summary ->
                _factoryResetState.value = FactoryResetUiState(
                    isResetting = false,
                    lastSummary = summary,
                    lastError = null
                )
                emitMessage("Banco de dados restaurado para o padrão de fábrica")
            }.onFailure { err ->
                val message = err.message ?: "Falha ao restaurar o banco de dados de fábrica"
                _factoryResetState.value = FactoryResetUiState(
                    isResetting = false,
                    lastSummary = null,
                    lastError = message
                )
                emitMessage(message)
            }
        }
    }

    fun dismissFactoryResetFeedback() {
        _factoryResetState.value = _factoryResetState.value.copy(
            lastSummary = null,
            lastError = null
        )
    }

    fun saveInboxConfig(
        owner: String,
        repo: String,
        branch: String,
        pathPrefix: String,
        autoCheckEnabled: Boolean,
        newTokenInput: String?
    ) {
        val inboxRepo = inboxRepository ?: return
        inboxRepo.saveConfig(
            owner = owner,
            repo = repo,
            branch = branch,
            pathPrefix = pathPrefix,
            autoCheckEnabled = autoCheckEnabled,
            newTokenInput = newTokenInput
        ).onSuccess {
            emitMessage("Configuração da NEXUS-INBOX salva com segurança")
        }.onFailure { err ->
            emitMessage(err.message ?: "Não foi possível salvar a configuração da NEXUS-INBOX")
        }
    }

    fun clearInboxToken() {
        val inboxRepo = inboxRepository ?: return
        inboxRepo.clearToken()
        emitMessage("Token da NEXUS-INBOX removido do dispositivo")
    }

    fun testInboxConnection(pendingTokenOverride: String? = null) {
        val inboxRepo = inboxRepository ?: return
        scope.launch {
            when (val res = inboxRepo.testConnection(pendingTokenOverride)) {
                is InboxConnectionTestResult.Success ->
                    emitMessage("Conexão OK: ${res.repoFullName} (${res.jsonFilesFound} JSON)")
                is InboxConnectionTestResult.Failure ->
                    emitMessage(res.message)
            }
        }
    }

    fun checkInboxNow() {
        val inboxRepo = inboxRepository ?: return
        scope.launch {
            inboxRepo.checkInboxNow(fromBackgroundWorker = false)
                .onSuccess { res ->
                    if (res.hasNewActionableItems) {
                        val total = res.combinedPreview.willCreateCount + res.combinedPreview.willUpdateCount
                        emitMessage("$total operação(ões) pronta(s) para revisão")
                    } else if (res.fileParseErrors.isNotEmpty()) {
                        emitMessage("Verificação concluída com ${res.fileParseErrors.size} alerta(s) de leitura")
                    } else {
                        emitMessage("Nenhuma operação nova pendente na NEXUS-INBOX")
                    }
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Não foi possível consultar a NEXUS-INBOX")
                }
        }
    }

    fun confirmInboxImport() {
        val inboxRepo = inboxRepository ?: return
        scope.launch {
            inboxRepo.confirmAndImportPending()
                .onSuccess { entry -> emitMessage(entry.summaryHeadline) }
                .onFailure { err -> emitMessage(err.message ?: "Erro ao aplicar alterações da NEXUS-INBOX") }
        }
    }

    fun discardInboxPreview() {
        inboxRepository?.discardPendingPreview()
    }

    fun dismissInboxLastSummary() {
        inboxRepository?.clearLastUpdateLogBanner()
    }
}
