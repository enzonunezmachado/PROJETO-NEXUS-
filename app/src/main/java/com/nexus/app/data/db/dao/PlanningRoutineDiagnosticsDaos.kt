package com.nexus.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nexus.app.data.db.entity.AuditHistoryEntity
import com.nexus.app.data.db.entity.BriefingHistoryEntity
import com.nexus.app.data.db.entity.ErrorLogEntity
import com.nexus.app.data.db.entity.GoalMilestoneEntity
import com.nexus.app.data.db.entity.GoalProgressLogEntity
import com.nexus.app.data.db.entity.PersonalGoalEntity
import com.nexus.app.data.db.entity.PersonalizationSettingsEntity
import com.nexus.app.data.db.entity.QuoteEntity
import com.nexus.app.data.db.entity.ReminderEntity
import com.nexus.app.data.db.entity.RoutineAssistantSettingsEntity
import com.nexus.app.domain.model.BriefingType
import com.nexus.app.domain.model.ReminderCategory
import com.nexus.app.domain.model.ReminderSourceType
import com.nexus.app.domain.model.ReminderStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditHistoryDao {
    @Query("SELECT * FROM audit_history ORDER BY occurredAt DESC LIMIT 100")
    fun observeLatest(): Flow<List<AuditHistoryEntity>>

    @Query("SELECT * FROM audit_history WHERE entityType = :entityType ORDER BY occurredAt DESC LIMIT :limit")
    fun observeLatestByEntityType(entityType: String, limit: Int = 50): Flow<List<AuditHistoryEntity>>

    @Query("SELECT * FROM audit_history ORDER BY occurredAt DESC")
    suspend fun getAllOnce(): List<AuditHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AuditHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AuditHistoryEntity>)

    @Query("DELETE FROM audit_history")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM audit_history")
    fun observeCount(): Flow<Int>
}

@Dao
interface ErrorLogDao {
    @Query("SELECT * FROM error_logs ORDER BY occurredAt DESC LIMIT 50")
    fun observeLatest50(): Flow<List<ErrorLogEntity>>

    @Query("SELECT * FROM error_logs ORDER BY occurredAt DESC")
    suspend fun getAllOnce(): List<ErrorLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ErrorLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ErrorLogEntity>)

    @Query("DELETE FROM error_logs")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM error_logs")
    fun observeCount(): Flow<Int>
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY triggerAt ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY triggerAt ASC")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status = :status ORDER BY triggerAt ASC")
    suspend fun getByStatus(status: ReminderStatus = ReminderStatus.ACTIVE): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Query(
        """
        SELECT * FROM reminders
        WHERE sourceType = :sourceType AND sourceId = :sourceId AND category = :category
        LIMIT 1
        """
    )
    suspend fun getBySourceAndCategory(
        sourceType: ReminderSourceType,
        sourceId: String,
        category: ReminderCategory
    ): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE sourceType = :sourceType AND sourceId = :sourceId")
    suspend fun getBySource(sourceType: ReminderSourceType, sourceId: String): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReminderEntity>)

    @Query(
        """
        UPDATE reminders
        SET status = :newStatus, updatedAt = :updatedAt
        WHERE sourceType = :sourceType AND sourceId = :sourceId AND category = :category
        """
    )
    suspend fun updateStatusForSourceCategory(
        sourceType: ReminderSourceType,
        sourceId: String,
        category: ReminderCategory,
        newStatus: ReminderStatus,
        updatedAt: Long
    )

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM reminders")
    fun observeCount(): Flow<Int>
}

@Dao
interface RoutineAssistantSettingsDao {
    @Query("SELECT * FROM routine_assistant_settings WHERE id = :id LIMIT 1")
    fun observeSettings(id: String = RoutineAssistantSettingsEntity.SINGLETON_ID): Flow<RoutineAssistantSettingsEntity?>

    @Query("SELECT * FROM routine_assistant_settings WHERE id = :id LIMIT 1")
    suspend fun getSettings(id: String = RoutineAssistantSettingsEntity.SINGLETON_ID): RoutineAssistantSettingsEntity?

    @Query("SELECT * FROM routine_assistant_settings")
    suspend fun getAllOnce(): List<RoutineAssistantSettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: RoutineAssistantSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RoutineAssistantSettingsEntity>)

    @Query("DELETE FROM routine_assistant_settings")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM routine_assistant_settings")
    fun observeCount(): Flow<Int>
}

@Dao
interface BriefingHistoryDao {
    @Query("SELECT * FROM briefing_history ORDER BY dateIso DESC, updatedAt DESC LIMIT 60")
    fun observeLatest(): Flow<List<BriefingHistoryEntity>>

    @Query("SELECT * FROM briefing_history ORDER BY dateIso DESC")
    suspend fun getAllOnce(): List<BriefingHistoryEntity>

    @Query("SELECT * FROM briefing_history WHERE briefingType = :type AND dateIso = :dateIso LIMIT 1")
    suspend fun getByTypeAndDate(type: BriefingType, dateIso: String): BriefingHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BriefingHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BriefingHistoryEntity>)

    @Query("DELETE FROM briefing_history")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM briefing_history")
    fun observeCount(): Flow<Int>
}

@Dao
interface PersonalizationSettingsDao {
    @Query("SELECT * FROM personalization_settings WHERE id = :id LIMIT 1")
    fun observeSettings(id: String = PersonalizationSettingsEntity.SINGLETON_ID): Flow<PersonalizationSettingsEntity?>

    @Query("SELECT * FROM personalization_settings WHERE id = :id LIMIT 1")
    suspend fun getSettings(id: String = PersonalizationSettingsEntity.SINGLETON_ID): PersonalizationSettingsEntity?

    @Query("SELECT * FROM personalization_settings")
    suspend fun getAllOnce(): List<PersonalizationSettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: PersonalizationSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PersonalizationSettingsEntity>)

    @Query("DELETE FROM personalization_settings")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM personalization_settings")
    fun observeCount(): Flow<Int>
}

@Dao
interface QuoteDao {
    @Query("SELECT * FROM quotes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<QuoteEntity>

    @Query("SELECT * FROM quotes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): QuoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(quote: QuoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<QuoteEntity>)

    @Query("DELETE FROM quotes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM quotes")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM quotes")
    fun observeCount(): Flow<Int>
}

@Dao
interface PersonalGoalDao {
    @Query("SELECT * FROM personal_goals ORDER BY CASE WHEN targetDateAt IS NULL THEN 1 ELSE 0 END, targetDateAt ASC, updatedAt DESC")
    fun observeAll(): Flow<List<PersonalGoalEntity>>

    @Query("SELECT * FROM personal_goals ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<PersonalGoalEntity>

    @Query("SELECT * FROM personal_goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PersonalGoalEntity?

    @Query(
        """
        SELECT * FROM personal_goals
        WHERE title LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR notes LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
        """
    )
    fun search(query: String): Flow<List<PersonalGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: PersonalGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PersonalGoalEntity>)

    @Query("DELETE FROM personal_goals WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM personal_goals")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM personal_goals")
    fun observeCount(): Flow<Int>
}

@Dao
interface GoalMilestoneDao {
    @Query("SELECT * FROM goal_milestones ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<GoalMilestoneEntity>>

    @Query("SELECT * FROM goal_milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getByGoalOnce(goalId: String): List<GoalMilestoneEntity>

    @Query("SELECT * FROM goal_milestones ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllOnce(): List<GoalMilestoneEntity>

    @Query("SELECT * FROM goal_milestones WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GoalMilestoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(milestone: GoalMilestoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalMilestoneEntity>)

    @Query("DELETE FROM goal_milestones WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM goal_milestones WHERE goalId = :goalId")
    suspend fun deleteByGoalId(goalId: String)

    @Query("DELETE FROM goal_milestones")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM goal_milestones")
    fun observeCount(): Flow<Int>
}

@Dao
interface GoalProgressLogDao {
    @Query("SELECT * FROM goal_progress_logs ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<GoalProgressLogEntity>>

    @Query("SELECT * FROM goal_progress_logs WHERE goalId = :goalId ORDER BY recordedAt DESC")
    suspend fun getByGoalOnce(goalId: String): List<GoalProgressLogEntity>

    @Query("SELECT * FROM goal_progress_logs ORDER BY recordedAt DESC")
    suspend fun getAllOnce(): List<GoalProgressLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: GoalProgressLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalProgressLogEntity>)

    @Query("DELETE FROM goal_progress_logs WHERE goalId = :goalId")
    suspend fun deleteByGoalId(goalId: String)

    @Query("DELETE FROM goal_progress_logs")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM goal_progress_logs")
    fun observeCount(): Flow<Int>
}
