package com.nexus.app.ui

import com.nexus.app.data.backup.BackupImportMode
import com.nexus.app.data.backup.BackupValidationResult
import com.nexus.app.data.market.MarketAlertRepository
import com.nexus.app.data.market.MarketHistoryRepository
import com.nexus.app.data.market.MarketQuoteRepository
import com.nexus.app.data.market.MarketWatchlistRepository
import com.nexus.app.data.repository.NexusRepository
import com.nexus.app.domain.model.FactoryResetExternalState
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
            val result = repository.restoreFactoryDatabase {
                val clearedFavs = marketWatchlistRepository?.clearAllLocalData() ?: 0
                val clearedAlerts = marketAlertRepository?.clearAllLocalData() ?: 0
                marketQuoteRepository?.clearAllLocalData()
                marketHistoryRepository?.clearAllLocalData()
                FactoryResetExternalState(
                    clearedMarketFavoritesCount = clearedFavs,
                    clearedMarketAlertsCount = clearedAlerts,
                    marketCachesCleared = (marketQuoteRepository != null || marketHistoryRepository != null)
                )
            }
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
}
