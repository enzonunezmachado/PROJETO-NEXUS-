package com.nexus.app.data.repository

import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.notifications.NexusNotificationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RepositoryCore(
    val database: NexusDatabase,
    val notificationScheduler: NexusNotificationScheduler?,
    private val onDataChanged: (suspend () -> Unit)?
) {
    val databaseMutationMutex = Mutex()

    suspend fun recordAudit(
        entityType: String,
        entityId: String,
        action: String,
        summary: String
    ) {
        val now = DateTimeUtils.nowEpochMillis()
        database.auditHistoryDao().insert(
            AuditHistoryEntity(
                id = UUID.randomUUID().toString(),
                entityType = entityType,
                entityId = entityId,
                action = action,
                summary = summary,
                occurredAt = now,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun logError(source: String, throwable: Throwable) {
        withContext(Dispatchers.IO) {
            runCatching {
                val now = DateTimeUtils.nowEpochMillis()
                database.errorLogDao().insert(
                    ErrorLogEntity(
                        id = UUID.randomUUID().toString(),
                        source = source,
                        message = throwable.message ?: throwable::class.simpleName ?: "Erro desconhecido",
                        stackTrace = throwable.stackTraceToString().take(4000),
                        occurredAt = now,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun clearErrorLogs(): Result<Unit> = safeDbCall("Diagnóstico") {
        database.errorLogDao().deleteAll()
    }

    suspend fun <T> safeDbCall(source: String, block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (ex: Throwable) {
                logError(source, ex)
                Result.failure(ex)
            }
        }

    suspend fun notifyWidgetsChanged() {
        runCatching { onDataChanged?.invoke() }
    }

    fun defaultRoutineSettings(now: Long): RoutineAssistantSettingsEntity =
        RoutineAssistantSettingsEntity(
            id = RoutineAssistantSettingsEntity.SINGLETON_ID,
            createdAt = now,
            updatedAt = now
        )

    fun defaultPersonalizationSettings(now: Long): PersonalizationSettingsEntity =
        PersonalizationSettingsEntity(
            id = PersonalizationSettingsEntity.SINGLETON_ID,
            dashboardBlocksJson = serializeDashboardBlocksImpl(defaultDashboardBlocksImpl()),
            createdAt = now,
            updatedAt = now
        )

    suspend fun getOrCreateRoutineSettings(now: Long): RoutineAssistantSettingsEntity {
        val existing = database.routineAssistantSettingsDao().getSettings()
        if (existing != null) return existing
        val created = defaultRoutineSettings(now)
        database.routineAssistantSettingsDao().upsert(created)
        return created
    }

    suspend fun getOrCreatePersonalizationSettings(now: Long): PersonalizationSettingsEntity {
        val existing = database.personalizationSettingsDao().getSettings()
        if (existing != null) return existing
        val created = defaultPersonalizationSettings(now)
        database.personalizationSettingsDao().upsert(created)
        return created
    }
}
