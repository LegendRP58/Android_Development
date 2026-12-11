package com.example.lab_5

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LogDao {
    companion object {
        const val MAX_LOGS = 10
    }

    // Новые записи сверху
    @Query("SELECT * FROM login_logs ORDER BY id DESC")
    abstract fun getAllLogs(): Flow<List<LogEntry>>

    @Insert
    abstract suspend fun insert(entry: LogEntry)

    // Оставляем только MAX_LOGS самых свежих записей
    @Query("DELETE FROM login_logs WHERE id NOT IN (SELECT id FROM login_logs ORDER BY id DESC LIMIT $MAX_LOGS)")
    abstract suspend fun trim()

    @Transaction
    open suspend fun insertAndTrim(entry: LogEntry) {
        insert(entry)
        trim()
    }
}
