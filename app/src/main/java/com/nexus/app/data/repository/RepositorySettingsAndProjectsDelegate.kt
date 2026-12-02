package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.domain.model.CategoryScope
import com.nexus.app.domain.model.ProjectStatus
import com.nexus.app.domain.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal class RepositorySettingsAndProjectsDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore
) {
    private val settingsDao = database.settingsDao()
    private val categoryDao = database.categoryDao()
    private val projectDao = database.projectDao()
    private val taskDao = database.taskDao()
    private val transactionDao = database.transactionDao()

    suspend fun saveSettings(
        userName: String,
        darkTheme: Boolean,
        declaredBalanceCents: Long? = null
    ): Result<Unit> = core.safeDbCall("Configurações") {
        val now = DateTimeUtils.nowEpochMillis()
        val existing = settingsDao.getSettings()
        settingsDao.upsert(
            SettingsEntity(
                id = SettingsEntity.SINGLETON_ID,
                userName = userName.trim().ifEmpty { "Enzo" },
                darkTheme = darkTheme,
                declaredBalanceCents = declaredBalanceCents ?: existing?.declaredBalanceCents ?: 0L,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        core.notifyWidgetsChanged()
    }

    suspend fun updateDeclaredBalance(balanceCents: Long): Result<Unit> =
        core.safeDbCall("Financeiro (Saldo)") {
            val now = DateTimeUtils.nowEpochMillis()
            val existing = settingsDao.getSettings()
            database.withTransaction {
                settingsDao.upsert(
                    SettingsEntity(
                        id = SettingsEntity.SINGLETON_ID,
                        userName = existing?.userName ?: "Enzo",
                        darkTheme = existing?.darkTheme ?: true,
                        declaredBalanceCents = balanceCents,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                core.recordAudit("Settings", SettingsEntity.SINGLETON_ID, "Saldo atualizado", "Saldo informado ajustado para ${DateTimeUtils.formatBrl(balanceCents)}")
            }
            core.notifyWidgetsChanged()
        }

    suspend fun saveCategory(
        id: String? = null,
        name: String,
        colorHex: String,
        scope: CategoryScope = CategoryScope.GENERAL
    ): Result<Unit> = core.safeDbCall("Categorias") {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "O nome da categoria é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { categoryDao.getById(it) }
        categoryDao.upsert(
            CategoryEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = cleanName,
                colorHex = colorHex.ifBlank { "#9A9A9A" },
                scope = scope,
                isDefault = existing?.isDefault ?: false,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> = core.safeDbCall("Categorias") {
        categoryDao.deleteById(categoryId)
    }

    suspend fun saveProject(
        id: String? = null,
        name: String,
        description: String,
        deadlineAt: Long?,
        status: ProjectStatus,
        priority: TaskPriority,
        goalId: String? = null
    ): Result<String> = core.safeDbCall("Projetos") {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "O nome do projeto é obrigatório." }
        val now = DateTimeUtils.nowEpochMillis()
        val existing = id?.let { projectDao.getById(it) }
        val projectId = existing?.id ?: UUID.randomUUID().toString()
        projectDao.upsert(
            ProjectEntity(
                id = projectId,
                name = cleanName,
                description = description.trim(),
                deadlineAt = deadlineAt,
                status = status,
                priority = priority,
                goalId = goalId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        core.notifyWidgetsChanged()
        projectId
    }

    suspend fun countTasksInProject(projectId: String): Int = withContext(Dispatchers.IO) {
        taskDao.countByProject(projectId)
    }

    suspend fun deleteProjectAndUnlinkTasks(projectId: String): Result<Unit> =
        core.safeDbCall("Projetos") {
            val now = DateTimeUtils.nowEpochMillis()
            database.withTransaction {
                taskDao.unlinkProject(projectId, now)
                transactionDao.unlinkProject(projectId, now)
                projectDao.deleteById(projectId)
            }
            core.notifyWidgetsChanged()
        }
}
