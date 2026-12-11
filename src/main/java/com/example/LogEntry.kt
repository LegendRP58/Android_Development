package com.example.lab_5

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "login_logs")
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val login: String,
    val action: String,
    val timestamp: String
)
