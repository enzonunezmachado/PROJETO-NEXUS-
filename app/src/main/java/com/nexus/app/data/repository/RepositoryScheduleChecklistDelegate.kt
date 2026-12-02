package com.nexus.app.data.repository

import androidx.room.withTransaction
import com.nexus.app.core.DateTimeUtils
import com.nexus.app.data.db.NexusDatabase
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.domain.rules.RecurrenceEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

internal class RepositoryScheduleChecklistDelegate(
    private val database: NexusDatabase,
    private val core: RepositoryCore,
    private val materializeAppointment: suspend (String, String) -> Result<String>,
    private val materializeEvent: suspend (String, String) -> Result<String>
) {
    private val appointmentDao = database.appointmentDao()
    private val eventDao = database.eventDao()
    private val taskRecurrenceDao = database.taskRecurrenceDao()
    private val scheduleChecklistItemDao = database.scheduleChecklistItemDao()

    fun observeAllScheduleChecklists(): Flow<List<ScheduleChecklistItemEntity>> =
        scheduleChecklistItemDao.observeAll()

    fun observeAppointmentChecklist(appointmentId: String): Flow<List<ScheduleChecklistItemEntity>> {
        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(appointmentId)
        if (virtualPair == null) {
            return scheduleChecklistItemDao.observeByAppointmentId(appointmentId)
        }
        return combine(
            appointmentDao.observeAll(),
            taskRecurrenceDao.observeAll(),
            scheduleChecklistItemDao.observeAll()
        ) { appointments, recurrences, items ->
            val materialized = appointments.firstOrNull {
                it.recurrenceId == virtualPair.first && it.occurrenceDateIso == virtualPair.second
            }
            if (materialized != null) {
                items.filter { it.appointmentId == materialized.id }
                    .sortedWith(compareBy<ScheduleChecklistItemEntity>({ it.sortOrder }, { it.createdAt }))
            } else {
                val rec = recurrences.firstOrNull { it.id == virtualPair.first } ?: return@combine emptyList()
                val (version, titles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(rec, virtualPair.second)
                titles.mapIndexed { idx, title ->
                    ScheduleChecklistItemEntity(
                        id = "virtual::${virtualPair.first}::${virtualPair.second}::$idx",
                        appointmentId = appointmentId,
                        eventId = null,
                        title = title,
                        isCompleted = false,
                        sortOrder = idx,
                        templateVersion = version,
                        createdAt = rec.createdAt,
                        updatedAt = rec.updatedAt
                    )
                }
            }
        }
    }

    fun observeEventChecklist(eventId: String): Flow<List<ScheduleChecklistItemEntity>> {
        val virtualPair = RecurrenceEngine.parseVirtualOccurrenceId(eventId)
        if (virtualPair == null) {
            return scheduleChecklistItemDao.observeByEventId(eventId)
        }
        return combine(
            eventDao.observeAll(),
            taskRecurrenceDao.observeAll(),
            scheduleChecklistItemDao.observeAll()
        ) { events, recurrences, items ->
            val materialized = events.firstOrNull {
                it.recurrenceId == virtualPair.first && it.occurrenceDateIso == virtualPair.second
            }
            if (materialized != null) {
                items.filter { it.eventId == materialized.id }
                    .sortedWith(compareBy<ScheduleChecklistItemEntity>({ it.sortOrder }, { it.createdAt }))
            } else {
                val rec = recurrences.firstOrNull { it.id == virtualPair.first } ?: return@combine emptyList()
                val (version, titles) = RecurrenceEngine.resolveChecklistTemplateVersionAndItems(rec, virtualPair.second)
                titles.mapIndexed { idx, title ->
                    ScheduleChecklistItemEntity(
                        id = "virtual::${virtualPair.first}::${virtualPair.second}::$idx",
                        appointmentId = null,
                        eventId = eventId,
                        title = title,
                        isCompleted = false,
                        sortOrder = idx,
                        templateVersion = version,
                        createdAt = rec.createdAt,
                        updatedAt = rec.updatedAt
                    )
                }
            }
        }
    }

    suspend fun addScheduleChecklistItem(
        appointmentId: String? = null,
        eventId: String? = null,
        title: String
    ): Result<String> = core.safeDbCall("Checklist") {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "O título do item de checklist é obrigatório." }
        require((appointmentId != null) xor (eventId != null)) {
            "Informe exatamente appointmentId ou eventId."
        }
        val now = DateTimeUtils.nowEpochMillis()
        val resolvedApptId = appointmentId?.let { raw ->
            val v = RecurrenceEngine.parseVirtualOccurrenceId(raw)
            if (v != null) materializeAppointment(v.first, v.second).getOrThrow() else raw
        }
        val resolvedEventId = eventId?.let { raw ->
            val v = RecurrenceEngine.parseVirtualOccurrenceId(raw)
            if (v != null) materializeEvent(v.first, v.second).getOrThrow() else raw
        }
        val existing = when {
            resolvedApptId != null -> scheduleChecklistItemDao.getByAppointmentId(resolvedApptId)
            resolvedEventId != null -> scheduleChecklistItemDao.getByEventId(resolvedEventId)
            else -> emptyList()
        }
        val nextSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val itemId = UUID.randomUUID().toString()
        scheduleChecklistItemDao.upsert(
            ScheduleChecklistItemEntity(
                id = itemId,
                appointmentId = resolvedApptId,
                eventId = resolvedEventId,
                title = cleanTitle,
                isCompleted = false,
                sortOrder = nextSortOrder,
                templateVersion = existing.firstOrNull()?.templateVersion ?: 1,
                createdAt = now,
                updatedAt = now
            )
        )
        core.notifyWidgetsChanged()
        itemId
    }

    suspend fun toggleScheduleChecklistItem(item: ScheduleChecklistItemEntity): Result<Unit> =
        core.safeDbCall("Checklist") {
            val persisted = scheduleChecklistItemDao.getById(item.id) ?: item
            scheduleChecklistItemDao.upsert(
                persisted.copy(
                    isCompleted = !persisted.isCompleted,
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
            core.notifyWidgetsChanged()
        }

    suspend fun updateScheduleChecklistItemTitle(itemId: String, title: String): Result<Unit> =
        core.safeDbCall("Checklist") {
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty()) { "O título do item de checklist é obrigatório." }
            val existing = scheduleChecklistItemDao.getById(itemId)
                ?: throw IllegalStateException("Item de checklist não encontrado.")
            scheduleChecklistItemDao.update(
                existing.copy(
                    title = cleanTitle,
                    updatedAt = DateTimeUtils.nowEpochMillis()
                )
            )
        }

    suspend fun deleteScheduleChecklistItem(itemId: String): Result<Unit> =
        core.safeDbCall("Checklist") {
            val existing = scheduleChecklistItemDao.getById(itemId) ?: return@safeDbCall
            val now = DateTimeUtils.nowEpochMillis()
            database.withTransaction {
                scheduleChecklistItemDao.deleteById(itemId)
                val remaining = when {
                    existing.appointmentId != null -> scheduleChecklistItemDao.getByAppointmentId(existing.appointmentId)
                    existing.eventId != null -> scheduleChecklistItemDao.getByEventId(existing.eventId)
                    else -> emptyList()
                }.sortedWith(compareBy<ScheduleChecklistItemEntity>({ it.sortOrder }, { it.createdAt }))
                if (remaining.isNotEmpty()) {
                    scheduleChecklistItemDao.insertAll(
                        remaining.mapIndexed { idx, row ->
                            if (row.sortOrder != idx) row.copy(sortOrder = idx, updatedAt = now) else row
                        }
                    )
                }
            }
            core.notifyWidgetsChanged()
        }

    suspend fun moveScheduleChecklistItem(itemId: String, directionDelta: Int): Result<Unit> =
        core.safeDbCall("Checklist") {
            val target = scheduleChecklistItemDao.getById(itemId) ?: return@safeDbCall
            val siblings = when {
                target.appointmentId != null -> scheduleChecklistItemDao.getByAppointmentId(target.appointmentId)
                target.eventId != null -> scheduleChecklistItemDao.getByEventId(target.eventId)
                else -> emptyList()
            }.sortedWith(compareBy<ScheduleChecklistItemEntity>({ it.sortOrder }, { it.createdAt })).toMutableList()
            val currentIdx = siblings.indexOfFirst { it.id == itemId }
            if (currentIdx == -1) return@safeDbCall
            val targetIdx = (currentIdx + directionDelta).coerceIn(0, siblings.lastIndex)
            if (targetIdx == currentIdx) return@safeDbCall
            val moved = siblings.removeAt(currentIdx)
            siblings.add(targetIdx, moved)
            val now = DateTimeUtils.nowEpochMillis()
            database.withTransaction {
                scheduleChecklistItemDao.insertAll(
                    siblings.mapIndexed { idx, row ->
                        row.copy(sortOrder = idx, updatedAt = now)
                    }
                )
            }
        }
}
