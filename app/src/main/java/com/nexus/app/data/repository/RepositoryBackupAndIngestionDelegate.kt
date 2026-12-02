package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.backup.BackupManager
import com.nexus.app.data.backup.BackupValidationResult
import com.nexus.app.data.backup.MergeSummary
import com.nexus.app.data.backup.NexusBackupPayload
import com.nexus.app.data.backup.RestoreSummary
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.ingestion.StructuredBatchPreview
import com.nexus.app.data.ingestion.StructuredBatchResult
import com.nexus.app.data.ingestion.StructuredInputEnvelope
import com.nexus.app.data.ingestion.StructuredInputProcessor
import com.nexus.app.domain.model.FactoryResetExternalState
import com.nexus.app.domain.model.FactoryResetSummary
import kotlinx.coroutines.sync.withLock

internal class RepositoryBackupAndIngestionDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val backupManager: BackupManager,
    private val reminderCoordinator: RepositoryReminderCoordinator,
    private val structuredInputProcessor: StructuredInputProcessor
) {
    private val settingsDao = database.settingsDao()
    private val categoryDao = database.categoryDao()
    private val projectDao = database.projectDao()
    private val eventDao = database.eventDao()
    private val taskDao = database.taskDao()
    private val subtaskDao = database.subtaskDao()
    private val appointmentDao = database.appointmentDao()
    private val creditCardDao = database.creditCardDao()
    private val statementDao = database.creditCardStatementDao()
    private val installmentPurchaseDao = database.installmentPurchaseDao()
    private val recurringRuleDao = database.recurringRuleDao()
    private val transactionDao = database.transactionDao()
    private val loanDao = database.loanDao()
    private val budgetDao = database.budgetDao()
    private val financialGoalDao = database.financialGoalDao()
    private val auditHistoryDao = database.auditHistoryDao()
    private val errorLogDao = database.errorLogDao()
    private val reminderDao = database.reminderDao()
    private val routineSettingsDao = database.routineAssistantSettingsDao()
    private val briefingHistoryDao = database.briefingHistoryDao()
    private val personalizationSettingsDao = database.personalizationSettingsDao()
    private val quoteDao = database.quoteDao()
    private val personalGoalDao = database.personalGoalDao()
    private val goalMilestoneDao = database.goalMilestoneDao()
    private val goalProgressLogDao = database.goalProgressLogDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val recurrenceExceptionDao = database.recurrenceExceptionDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()

    suspend fun exportBackupJson(): Result<String> = core.safeDbCall("Backup (Exportação JSON)") {
        backupManager.exportToJson()
    }

    suspend fun exportFinancialCsv(): Result<String> = core.safeDbCall("Financeiro (Exportação CSV)") {
        backupManager.exportFinancialCsv()
    }

    fun validateBackupJson(rawJson: String): BackupValidationResult =
        backupManager.validateAndParse(rawJson)

    suspend fun restoreBackupAtomically(payload: NexusBackupPayload): Result<RestoreSummary> =
        core.safeDbCall("Backup (Restauração)") {
            core.databaseMutationMutex.withLock {
                val summary = backupManager.restoreAtomically(payload)
                reminderCoordinator.rescheduleAllRemindersInternal()
                core.notifyWidgetsChanged()
                summary
            }
        }

    fun validateBackupForMerge(payload: NexusBackupPayload): String? =
        backupManager.validateForMerge(payload)

    suspend fun previewBackupMerge(payload: NexusBackupPayload): Result<MergeSummary> =
        core.safeDbCall("Backup (Prévia de mesclagem)") {
            backupManager.previewMerge(payload)
        }

    suspend fun mergeBackupAtomically(payload: NexusBackupPayload): Result<MergeSummary> =
        core.safeDbCall("Backup (Mesclagem)") {
            core.databaseMutationMutex.withLock {
                val summary = backupManager.mergeBackupAtomically(payload)
                reminderCoordinator.rescheduleAllRemindersInternal()
                core.notifyWidgetsChanged()
                summary
            }
        }

    suspend fun restoreFactoryDatabase(
        onClearExternalStateInsideTx: suspend () -> FactoryResetExternalState = { FactoryResetExternalState() }
    ): Result<FactoryResetSummary> = core.safeDbCall("Restauração de Fábrica") {
        core.databaseMutationMutex.withLock {
            val now = DateTimeUtils.nowEpochMillis()
            val reminderIdsToCancel = reminderDao.getAllOnce().map { it.id }
            val deletedRowsTotal = countAllDatabaseRowsInternal()

            var externalOutcome = FactoryResetExternalState()
            val restoredCategories = defaultFactoryCategoriesImpl(now)

            database.withTransaction {
                goalProgressLogDao.deleteAll()
                goalMilestoneDao.deleteAll()
                reminderDao.deleteAll()
                briefingHistoryDao.deleteAll()
                routineSettingsDao.deleteAll()
                personalizationSettingsDao.deleteAll()
                quoteDao.deleteAll()
                transactionDao.deleteAll()
                subtaskDao.deleteAll()
                scheduleChecklistItemDao.deleteAll()
                recurrenceExceptionDao.deleteAll()
                taskDao.deleteAll()
                taskRecurrenceDao.deleteAll()
                appointmentDao.deleteAll()
                installmentPurchaseDao.deleteAll()
                recurringRuleDao.deleteAll()
                statementDao.deleteAll()
                budgetDao.deleteAll()
                financialGoalDao.deleteAll()
                loanDao.deleteAll()
                eventDao.deleteAll()
                creditCardDao.deleteAll()
                projectDao.deleteAll()
                personalGoalDao.deleteAll()
                categoryDao.deleteAll()
                settingsDao.deleteAll()
                auditHistoryDao.deleteAll()
                errorLogDao.deleteAll()

                settingsDao.upsert(
                    SettingsEntity(
                        id = SettingsEntity.SINGLETON_ID,
                        userName = "Enzo",
                        darkTheme = true,
                        declaredBalanceCents = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                categoryDao.insertAll(restoredCategories)
                routineSettingsDao.upsert(core.defaultRoutineSettings(now))
                personalizationSettingsDao.upsert(core.defaultPersonalizationSettings(now))

                externalOutcome = onClearExternalStateInsideTx()
            }

            core.notificationScheduler?.cancelAllScheduledAndDisplayedNotifications(reminderIdsToCancel)
            core.notifyWidgetsChanged()

            FactoryResetSummary(
                deletedRowsTotal = deletedRowsTotal,
                cancelledRemindersCount = reminderIdsToCancel.size,
                clearedMarketFavoritesCount = externalOutcome.clearedMarketFavoritesCount,
                clearedMarketAlertsCount = externalOutcome.clearedMarketAlertsCount,
                marketCachesCleared = externalOutcome.marketCachesCleared,
                inboxTrackingCleared = externalOutcome.inboxTrackingCleared,
                preservedCredentials = externalOutcome.preservedCredentials,
                preservedInboxConfig = externalOutcome.preservedInboxConfig,
                restoredDefaultCategoriesCount = restoredCategories.size
            )
        }
    }

    private suspend fun countAllDatabaseRowsInternal(): Int {
        return settingsDao.getAllOnce().size +
            categoryDao.getAllOnce().size +
            projectDao.getAllOnce().size +
            eventDao.getAllOnce().size +
            taskDao.getAllOnce().size +
            subtaskDao.getAllOnce().size +
            appointmentDao.getAllOnce().size +
            creditCardDao.getAllOnce().size +
            statementDao.getAllOnce().size +
            installmentPurchaseDao.getAllOnce().size +
            recurringRuleDao.getAllOnce().size +
            transactionDao.getAllOnce().size +
            loanDao.getAllOnce().size +
            budgetDao.getAllOnce().size +
            financialGoalDao.getAllOnce().size +
            auditHistoryDao.getAllOnce().size +
            errorLogDao.getAllOnce().size +
            reminderDao.getAllOnce().size +
            routineSettingsDao.getAllOnce().size +
            briefingHistoryDao.getAllOnce().size +
            personalizationSettingsDao.getAllOnce().size +
            quoteDao.getAllOnce().size +
            personalGoalDao.getAllOnce().size +
            goalMilestoneDao.getAllOnce().size +
            goalProgressLogDao.getAllOnce().size +
            taskRecurrenceDao.getAllOnce().size +
            recurrenceExceptionDao.getAllOnce().size +
            scheduleChecklistItemDao.getAllOnce().size
    }

    suspend fun previewStructuredInputJson(rawJson: String): Result<StructuredBatchPreview> =
        core.safeDbCall("Entrada Estruturada (Prévia JSON)") {
            structuredInputProcessor.previewJson(rawJson)
        }

    suspend fun previewStructuredInputEnvelope(
        envelope: StructuredInputEnvelope
    ): Result<StructuredBatchPreview> =
        core.safeDbCall("Entrada Estruturada (Prévia)") {
            structuredInputProcessor.previewEnvelope(envelope)
        }

    suspend fun processStructuredInputJson(
        rawJson: String,
        atomicBatch: Boolean = false
    ): Result<StructuredBatchResult> =
        core.safeDbCall("Entrada Estruturada (JSON)") {
            core.databaseMutationMutex.withLock {
                val result = structuredInputProcessor.processJson(rawJson, atomicBatch = atomicBatch)
                if (result.totalAppliedCount > 0) {
                    reminderCoordinator.rescheduleAllRemindersInternal()
                    core.notifyWidgetsChanged()
                }
                result
            }
        }

    suspend fun processStructuredInputEnvelope(
        envelope: StructuredInputEnvelope,
        atomicBatch: Boolean = false
    ): Result<StructuredBatchResult> =
        core.safeDbCall("Entrada Estruturada") {
            core.databaseMutationMutex.withLock {
                val result = structuredInputProcessor.processEnvelope(envelope, atomicBatch = atomicBatch)
                if (result.totalAppliedCount > 0) {
                    reminderCoordinator.rescheduleAllRemindersInternal()
                    core.notifyWidgetsChanged()
                }
                result
            }
        }

    suspend fun recordInboxImportLog(batchId: String, serializedSummaryJson: String): Result<Unit> =
        core.safeDbCall("Histórico NEXUS-INBOX") {
            core.recordAudit(
                entityType = NexusRepository.AUDIT_ENTITY_INBOX_IMPORT_LOG,
                entityId = batchId,
                action = "IMPORT_CONFIRMED",
                summary = serializedSummaryJson
            )
        }
}
