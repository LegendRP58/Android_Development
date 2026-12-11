package com.example.lab_5

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log

/**
 * Слой доступа к БД для UI.
 *
 * Каждый запрос выполняется в ОТДЕЛЬНОМ потоке (Thread), чтобы не блокировать UI thread.
 * Результат возвращается в UI thread через Handler + Looper + Message
 */
class UserRepository(context: Context, private val userDao: UserDao) {
    private val appContext = context.applicationContext

    /** Обёртка над действием, которое нужно выполнить в UI-потоке  */
    private class DbResponse(val deliver: () -> Unit)

    // Looper главного (UI) потока: Handler, созданный с ним, обрабатывает сообщения в UI thread
    private val uiLooper: Looper = Looper.getMainLooper()

    private val uiHandler = object : Handler(uiLooper) {
        override fun handleMessage(msg: Message) {
            // Этот код уже работает в UI thread - можно менять состояние интерфейса
            when (msg.what) {
                MSG_RESULT, MSG_ERROR -> (msg.obj as DbResponse).deliver()
            }
        }
    }

    // ---------------- Публичные методы (вызываются из UI) ----------------

    /** Проверка логина и пароля. */
    fun authenticate(
        login: String,
        password: String,
        onError: (Throwable) -> Unit = {},
        onResult: (User?) -> Unit
    ) = execute(onError, onResult) {
        userDao.authenticate(login, password)
    }

    /**
     * Регистрация: первый зарегистрированный пользователь становится администратором.
     * Возвращает сохранённого пользователя (уже с настоящим id из БД).
     */
    fun registerUser(
        user: User,
        onError: (Throwable) -> Unit = {},
        onResult: (User) -> Unit
    ) = execute(onError, onResult) {
        val count = userDao.getUserCount()
        val userToSave = if (count == 0) user.copy(isAdmin = true) else user
        val newId = userDao.insertUser(userToSave)
        userToSave.copy(id = newId.toInt())
    }

    /** Загрузка списка всех пользователей. */
    fun loadAllUsers(
        onError: (Throwable) -> Unit = {},
        onResult: (List<User>) -> Unit
    ) = execute(onError, onResult) {
        userDao.getAllUsers()
    }

    /** Назначение пользователя администратором. */
    fun makeAdmin(
        userId: Int,
        onError: (Throwable) -> Unit = {},
        onResult: () -> Unit
    ) = execute<Unit>(onError, { onResult() }) {
        userDao.makeAdmin(userId)
    }

    /** Сохранение пути к фото аватара. */
    fun updateAvatar(
        userId: Int,
        path: String,
        onError: (Throwable) -> Unit = {},
        onResult: () -> Unit
    ) = execute<Unit>(onError, { onResult() }) {
        userDao.updateAvatar(userId, path)
    }

    /** Вызывать в onDestroy: отменяет доставку ещё не обработанных сообщений. */
    fun release() {
        uiHandler.removeCallbacksAndMessages(null)
    }

    // ---------------- Внутренняя реализация ----------------

    /**
     * Запускает [query] в отдельном потоке, перед этим имитирует задержку (если включена),
     * затем отправляет результат в UI thread сообщением.
     */
    private fun <T> execute(
        onError: (Throwable) -> Unit,
        onResult: (T) -> Unit,
        query: () -> T
    ) {
        // Настройка читается в UI-потоке, в поток запроса передаётся готовое значение
        val delayMs = DbSettings.getDelayMs(appContext)

        Thread({
            val threadName = Thread.currentThread().name
            try {
                Log.d(TAG, "[$threadName] запрос к БД начат, задержка = $delayMs мс")
                simulateDelay(delayMs)
                val result = query()
                Log.d(TAG, "[$threadName] запрос к БД выполнен")

                val message = Message.obtain(uiHandler, MSG_RESULT, DbResponse { onResult(result) })
                uiHandler.sendMessage(message)
            } catch (e: Exception) {
                Log.e(TAG, "[$threadName] ошибка при обращении к БД", e)
                val message = Message.obtain(uiHandler, MSG_ERROR, DbResponse { onError(e) })
                uiHandler.sendMessage(message)
            }
        }, "db-thread").start()
    }

    /** Имитация долгого обращения к БД. Блокирует только фоновый поток, не UI. */
    private fun simulateDelay(delayMs: Long) {
        if (delayMs > 0) Thread.sleep(delayMs)
    }

    private companion object {
        const val TAG = "UserRepository"
        const val MSG_RESULT = 1
        const val MSG_ERROR = 2
    }
}
