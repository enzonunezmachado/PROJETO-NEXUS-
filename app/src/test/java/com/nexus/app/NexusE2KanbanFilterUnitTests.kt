package com.nexus.app

import com.nexus.app.data.db.entity.TaskEntity
import com.nexus.app.domain.model.TaskStatus
import com.nexus.app.domain.rules.TaskRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusE2KanbanFilterUnitTests {

    private val now = 1_800_000_000_000L
    private val dayMs = 86_400_000L

    private fun task(
        status: TaskStatus,
        completedAt: Long? = null,
        updatedAt: Long = now
    ) = TaskEntity(
        id = "t-${status.name}",
        title = "Teste ${status.label}",
        status = status,
        completedAt = completedAt,
        updatedAt = updatedAt,
        createdAt = now - 30 * dayMs
    )

    @Test
    fun `kanban excludes cancelled and old completed tasks by default`() {
        val active = task(TaskStatus.IN_PROGRESS)
        val recentCompleted = task(TaskStatus.COMPLETED, completedAt = now - 5 * dayMs)
        val oldCompleted = task(TaskStatus.COMPLETED, completedAt = now - 20 * dayMs)
        val cancelled = task(TaskStatus.CANCELLED)

        assertTrue(TaskRules.isIncludedInKanban(active, includeHistory = false, nowEpoch = now))
        assertTrue(TaskRules.isIncludedInKanban(recentCompleted, includeHistory = false, nowEpoch = now))
        assertFalse(TaskRules.isIncludedInKanban(oldCompleted, includeHistory = false, nowEpoch = now))
        assertFalse(TaskRules.isIncludedInKanban(cancelled, includeHistory = false, nowEpoch = now))
    }

    @Test
    fun `kanban includes cancelled and old completed tasks when history is enabled`() {
        val oldCompleted = task(TaskStatus.COMPLETED, completedAt = now - 45 * dayMs)
        val cancelled = task(TaskStatus.CANCELLED)

        assertTrue(TaskRules.isIncludedInKanban(oldCompleted, includeHistory = true, nowEpoch = now))
        assertTrue(TaskRules.isIncludedInKanban(cancelled, includeHistory = true, nowEpoch = now))
    }
}
