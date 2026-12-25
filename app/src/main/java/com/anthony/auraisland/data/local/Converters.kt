package com.anthony.auraisland.data.local

import androidx.room.TypeConverter
import com.anthony.auraisland.data.model.TaskPriority

class Converters {
    @TypeConverter
    fun fromPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toPriority(value: String): TaskPriority = TaskPriority.fromString(value)
}
