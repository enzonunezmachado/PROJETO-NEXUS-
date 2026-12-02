package com.nexus.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexus.app.data.db.entity.EventEntity
import com.nexus.app.data.db.entity.ProjectEntity
import com.nexus.app.data.db.entity.SubtaskEntity
import com.nexus.app.data.db.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query(
        """
        SELECT * FROM projects
        WHERE name LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
        """
    )
    fun search(query: String): Flow<List<ProjectEntity>>

    @Query("UPDATE projects SET goalId = :goalId, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateGoalLink(projectId: String, goalId: String?, updatedAt: Long)

    @Query("UPDATE projects SET goalId = NULL, updatedAt = :updatedAt WHERE goalId = :goalId")
    suspend fun unlinkGoal(goalId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ProjectEntity>)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM projects")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM projects")
    fun observeCount(): Flow<Int>
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY startAt ASC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events ORDER BY startAt ASC")
    suspend fun getAllOnce(): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EventEntity?

    @Query(
        """
        SELECT * FROM events
        WHERE name LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR locationName LIKE '%' || :query || '%'
           OR address LIKE '%' || :query || '%'
           OR city LIKE '%' || :query || '%'
        ORDER BY startAt ASC
        """
    )
    fun search(query: String): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE recurrenceId = :recurrenceId AND occurrenceDateIso = :occurrenceDateIso LIMIT 1")
    suspend fun getByRecurrenceAndDate(recurrenceId: String, occurrenceDateIso: String): EventEntity?

    @Query("SELECT * FROM events WHERE recurrenceId = :recurrenceId ORDER BY startAt ASC, createdAt ASC")
    suspend fun getByRecurrenceId(recurrenceId: String): List<EventEntity>

    @Query("UPDATE events SET recurrenceId = NULL, updatedAt = :updatedAt WHERE recurrenceId = :recurrenceId")
    suspend fun unlinkRecurrence(recurrenceId: String, updatedAt: Long)

    @Query("UPDATE events SET coverUri = :coverUri, coverTintMonochrome = :monochrome, updatedAt = :updatedAt WHERE id = :eventId")
    suspend fun updateCover(eventId: String, coverUri: String?, monochrome: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: EventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<EventEntity>)

    @Update
    suspend fun update(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM events WHERE recurrenceId = :recurrenceId AND eventStatus != 'ATTENDED'")
    suspend fun deleteNonAttendedByRecurrence(recurrenceId: String)

    @Query("DELETE FROM events")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM events")
    fun observeCount(): Flow<Int>
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, updatedAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueAt IS NOT NULL ORDER BY dueAt ASC")
    fun observeTasksWithDueDate(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE projectId = :projectId")
    suspend fun countByProject(projectId: String): Int

    @Query("UPDATE tasks SET projectId = NULL, updatedAt = :updatedAt WHERE projectId = :projectId")
    suspend fun unlinkProject(projectId: String, updatedAt: Long)

    @Query("UPDATE tasks SET eventId = NULL, updatedAt = :updatedAt WHERE eventId = :eventId")
    suspend fun unlinkEvent(eventId: String, updatedAt: Long)

    @Query("UPDATE tasks SET goalId = :goalId, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun updateGoalLink(taskId: String, goalId: String?, updatedAt: Long)

    @Query("UPDATE tasks SET goalId = NULL, updatedAt = :updatedAt WHERE goalId = :goalId")
    suspend fun unlinkGoal(goalId: String, updatedAt: Long)

    @Query(
        """
        SELECT * FROM tasks
        WHERE title LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR notes LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
        """
    )
    fun search(query: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE recurrenceId = :recurrenceId AND occurrenceDateIso = :occurrenceDateIso LIMIT 1")
    suspend fun getByRecurrenceAndDate(recurrenceId: String, occurrenceDateIso: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE recurrenceId = :recurrenceId ORDER BY dueAt ASC, createdAt ASC")
    suspend fun getByRecurrenceId(recurrenceId: String): List<TaskEntity>

    @Query("UPDATE tasks SET recurrenceId = NULL, updatedAt = :updatedAt WHERE recurrenceId = :recurrenceId")
    suspend fun unlinkRecurrence(recurrenceId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks WHERE recurrenceId = :recurrenceId AND status != 'COMPLETED'")
    suspend fun deleteNonCompletedByRecurrence(recurrenceId: String)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM tasks")
    fun observeCount(): Flow<Int>
}

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC, createdAt ASC")
    fun observeByTaskId(taskId: String): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllOnce(): List<SubtaskEntity>

    @Query("SELECT * FROM subtasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubtaskEntity?

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getByTaskId(taskId: String): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subtask: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SubtaskEntity>)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteByTaskId(taskId: String)

    @Query("DELETE FROM subtasks")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM subtasks")
    fun observeCount(): Flow<Int>
}
