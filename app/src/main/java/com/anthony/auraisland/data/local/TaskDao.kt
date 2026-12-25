package com.anthony.auraisland.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query(
        """
        SELECT * FROM tasks
        ORDER BY isCompleted ASC,
                 CASE WHEN dueDateTime IS NULL THEN 1 ELSE 0 END ASC,
                 dueDateTime ASC,
                 createdAt DESC
        """
    )
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 0
        ORDER BY CASE WHEN dueDateTime IS NULL THEN 1 ELSE 0 END ASC,
                 dueDateTime ASC,
                 createdAt DESC
        """
    )
    fun observePendingTasks(): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 0 AND dueDateTime IS NOT NULL
        ORDER BY dueDateTime ASC
        """
    )
    suspend fun getPendingTasksWithAlarm(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :taskId")
    suspend fun setCompleted(taskId: Long, completed: Boolean)

    @Query("UPDATE tasks SET dueDateTime = :newDueDateTime, isCompleted = 0 WHERE id = :taskId")
    suspend fun updateDueDateTime(taskId: Long, newDueDateTime: Long)
}
