package com.example.lab_5

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LoginLogger {
    private fun now(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

    suspend fun logLogin(logDao: LogDao, login: String) {
        logDao.insertAndTrim(LogEntry(login = login, action = "ВХОД", timestamp = now()))
    }

    suspend fun logRegistration(logDao: LogDao, login: String) {
        logDao.insertAndTrim(LogEntry(login = login, action = "РЕГИСТРАЦИЯ", timestamp = now()))
    }
}
