package com.nexus.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexus.app.data.db.entity.AppointmentEntity
import com.nexus.app.data.db.entity.CategoryEntity
import com.nexus.app.data.db.entity.RecurrenceExceptionEntity
import com.nexus.app.data.db.entity.ScheduleChecklistItemEntity
import com.nexus.app.data.db.entity.SettingsEntity
import com.nexus.app.data.db.entity.TaskRecurrenceEntity
import com.nexus.app.domain.model.RecurrenceDomain
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = :id LIMIT 1")
    fun observeSettings(id: String = SettingsEntity.SINGLETON_ID): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = :id LIMIT 1")
    suspend fun getSettings(id: String = SettingsEntity.SINGLETON_ID): SettingsEntity?

    @Query("SELECT * FROM settings")
    suspend fun getAllOnce(): List<SettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SettingsEntity>)

    @Query("DELETE FROM settings")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM settings")
    fun observeCount(): Flow<Int>
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM categories")
    fun observeCount(): Flow<Int>
}

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments ORDER BY startAt ASC")
    fun observeAll(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments ORDER BY startAt ASC")
    suspend fun getAllOnce(): List<AppointmentEntity>

    @Query("SELECT * FROM appointments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AppointmentEntity?

    @Query(
        """
        SELECT * FROM appointments
        WHERE title LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR location LIKE '%' || :query || '%'
        ORDER BY startAt ASC
        """
    )
    fun search(query: String): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments WHERE recurrenceId = :recurrenceId AND occurrenceDateIso = :occurrenceDateIso LIMIT 1")
    suspend fun getByRecurrenceAndDate(recurrenceId: String, occurrenceDateIso: String): AppointmentEntity?

    @Query("SELECT * FROM appointments WHERE recurrenceId = :recurrenceId ORDER BY startAt ASC, createdAt ASC")
    suspend fun getByRecurrenceId(recurrenceId: String): List<AppointmentEntity>

    @Query("UPDATE appointments SET recurrenceId = NULL, updatedAt = :updatedAt WHERE recurrenceId = :recurrenceId")
    suspend fun unlinkRecurrence(recurrenceId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(appointment: AppointmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(appointment: AppointmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AppointmentEntity>)

    @Update
    suspend fun update(appointment: AppointmentEntity)

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM appointments WHERE recurrenceId = :recurrenceId")
    suspend fun deleteByRecurrenceId(recurrenceId: String)

    @Query("DELETE FROM appointments")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM appointments WHERE eventId = :eventId")
    suspend fun countByEvent(eventId: String): Int

    @Query("UPDATE appointments SET eventId = NULL, updatedAt = :updatedAt WHERE eventId = :eventId")
    suspend fun unlinkEvent(eventId: String, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM appointments")
    fun observeCount(): Flow<Int>
}

@Dao
interface TaskRecurrenceDao {
    @Query("SELECT * FROM recurrences ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TaskRecurrenceEntity>>

    @Query("SELECT * FROM recurrences ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<TaskRecurrenceEntity>

    @Query("SELECT * FROM recurrences WHERE isActive = 1 ORDER BY createdAt ASC")
    suspend fun getActiveOnce(): List<TaskRecurrenceEntity>

    @Query("SELECT * FROM recurrences WHERE domain = :domain ORDER BY createdAt ASC")
    suspend fun getByDomainOnce(domain: RecurrenceDomain): List<TaskRecurrenceEntity>

    @Query("SELECT * FROM recurrences WHERE domain = :domain AND isActive = 1 ORDER BY createdAt ASC")
    suspend fun getActiveByDomainOnce(domain: RecurrenceDomain): List<TaskRecurrenceEntity>

    @Query("SELECT * FROM recurrences WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskRecurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recurrence: TaskRecurrenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TaskRecurrenceEntity>)

    @Query("DELETE FROM recurrences WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recurrences")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM recurrences")
    fun observeCount(): Flow<Int>
}

@Dao
interface RecurrenceExceptionDao {
    @Query("SELECT * FROM recurrence_exceptions ORDER BY occurrenceDateIso ASC")
    fun observeAll(): Flow<List<RecurrenceExceptionEntity>>

    @Query("SELECT * FROM recurrence_exceptions ORDER BY occurrenceDateIso ASC")
    suspend fun getAllOnce(): List<RecurrenceExceptionEntity>

    @Query("SELECT * FROM recurrence_exceptions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecurrenceExceptionEntity?

    @Query("SELECT * FROM recurrence_exceptions WHERE recurrenceId = :recurrenceId ORDER BY occurrenceDateIso ASC")
    suspend fun getByRecurrenceId(recurrenceId: String): List<RecurrenceExceptionEntity>

    @Query("SELECT * FROM recurrence_exceptions WHERE recurrenceId = :recurrenceId AND occurrenceDateIso = :occurrenceDateIso LIMIT 1")
    suspend fun getByRecurrenceAndDate(recurrenceId: String, occurrenceDateIso: String): RecurrenceExceptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(exception: RecurrenceExceptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecurrenceExceptionEntity>)

    @Query("DELETE FROM recurrence_exceptions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recurrence_exceptions WHERE recurrenceId = :recurrenceId")
    suspend fun deleteByRecurrenceId(recurrenceId: String)

    @Query("DELETE FROM recurrence_exceptions")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM recurrence_exceptions")
    fun observeCount(): Flow<Int>
}

@Dao
interface ScheduleChecklistItemDao {
    @Query("SELECT * FROM schedule_checklist_items ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<ScheduleChecklistItemEntity>>

    @Query("SELECT * FROM schedule_checklist_items WHERE appointmentId = :appointmentId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeByAppointmentId(appointmentId: String): Flow<List<ScheduleChecklistItemEntity>>

    @Query("SELECT * FROM schedule_checklist_items WHERE eventId = :eventId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeByEventId(eventId: String): Flow<List<ScheduleChecklistItemEntity>>

    @Query("SELECT * FROM schedule_checklist_items ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllOnce(): List<ScheduleChecklistItemEntity>

    @Query("SELECT * FROM schedule_checklist_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ScheduleChecklistItemEntity?

    @Query("SELECT * FROM schedule_checklist_items WHERE appointmentId = :appointmentId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getByAppointmentId(appointmentId: String): List<ScheduleChecklistItemEntity>

    @Query("SELECT * FROM schedule_checklist_items WHERE eventId = :eventId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getByEventId(eventId: String): List<ScheduleChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ScheduleChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: ScheduleChecklistItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduleChecklistItemEntity>)

    @Update
    suspend fun update(item: ScheduleChecklistItemEntity)

    @Query("DELETE FROM schedule_checklist_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM schedule_checklist_items WHERE appointmentId = :appointmentId")
    suspend fun deleteByAppointmentId(appointmentId: String)

    @Query("DELETE FROM schedule_checklist_items WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)

    @Query("DELETE FROM schedule_checklist_items")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM schedule_checklist_items")
    fun observeCount(): Flow<Int>
}
