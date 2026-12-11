package com.example.lab_5

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Message
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object LoginLogger {
    private const val TAG = "LoginLogger"
    private const val LOG_FILE_NAME = "auth_logs.txt"
    private const val GUEST_NAME = "Гость"

    // Сообщения в очередь потока логгера
    private const val MSG_WRITE = 1
    private const val MSG_READ = 2

    // Сообщение в очередь UI-потока
    private const val MSG_READ_RESULT = 3

    private class WriteTask(val file: File, val timeMillis: Long, val text: String)

    private class ReadTask(val file: File, val onResult: (String) -> Unit)
    private class ReadResult(val text: String, val onResult: (String) -> Unit)

    // Используется только в потоке логгера (SimpleDateFormat не потокобезопасен)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    // Handler UI-потока: всё, что он обрабатывает, выполняется в UI thread
    private val uiHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                MSG_READ_RESULT -> {
                    val result = msg.obj as ReadResult
                    result.onResult(result.text)
                }
            }
        }
    }

    // Поток логгера создаётся при первом обращении и живёт, пока жив процесс приложения
    private val loggerHandler: Handler by lazy {
        val thread = HandlerThread("logger-thread").apply { start() }
        object : Handler(thread.looper) {
            override fun handleMessage(msg: Message) {
                when (msg.what) {
                    MSG_WRITE -> write(msg.obj as WriteTask)
                    MSG_READ -> read(msg.obj as ReadTask)
                }
            }
        }
    }

    // ---------------- Публичные методы (вызываются из UI) ----------------

    fun logLogin(context: Context, login: String) {
        enqueue(context, "Пользователь '$login' выполнил ВХОД в систему.")
    }

    fun logRegistration(context: Context, login: String) {
        enqueue(context, "Пользователь '$login' успешно ЗАРЕГИСТРИРОВАН.")
    }

    fun logButtonClick(context: Context, login: String?, buttonName: String) {
        val who = if (login.isNullOrBlank()) GUEST_NAME else "Пользователь '$login'"
        enqueue(context, "$who нажал кнопку «$buttonName».")
    }

    fun readLogs(context: Context, onResult: (String) -> Unit) {
        val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
        loggerHandler.sendMessage(Message.obtain(loggerHandler, MSG_READ, ReadTask(file, onResult)))
    }

    fun release() {
        uiHandler.removeCallbacksAndMessages(null)
    }

    // ---------------- Внутренняя реализация ----------------

    private fun enqueue(context: Context, text: String) {
        val appContext = context.applicationContext
        val task = WriteTask(
            file = File(appContext.filesDir, LOG_FILE_NAME),
            timeMillis = System.currentTimeMillis(), // время фиксируется в момент нажатия, а не записи
            text = text
        )
        loggerHandler.sendMessage(Message.obtain(loggerHandler, MSG_WRITE, task))
    }

    private fun write(task: WriteTask) {
        val threadName = Thread.currentThread().name
        try {
            val currentDate = dateFormat.format(Date(task.timeMillis))
            task.file.appendText("[$currentDate] ${task.text}\n")
            Log.d(TAG, "[$threadName] ${task.text}")
        } catch (e: Exception) {
            Log.e(TAG, "[$threadName] ошибка записи лога", e)
        }
    }

    /** Выполняется в потоке логгера. */
    private fun read(task: ReadTask) {
        val threadName = Thread.currentThread().name
        val text = try {
            if (task.file.exists()) task.file.readText() else "Логи отсутствуют."
        } catch (e: Exception) {
            Log.e(TAG, "[$threadName] ошибка чтения лога", e)
            "Не удалось прочитать логи: ${e.message}"
        }
        uiHandler.sendMessage(Message.obtain(uiHandler, MSG_READ_RESULT, ReadResult(text, task.onResult)))
    }
}
