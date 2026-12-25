package com.anthony.auraisland.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.anthony.auraisland.data.model.TaskPriority

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDateTime: Long? = null,
    val category: String = "General",
    val createdAt: Long = System.currentTimeMillis()
)
