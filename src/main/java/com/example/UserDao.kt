package com.example.lab_5

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/**
 * Все методы - обычные (блокирующие), БЕЗ suspend и Flow.
 * Room запрещает вызывать их в UI-потоке, поэтому они вызываются
 * только из отдельных потоков, которые создаёт UserRepository.
 */
@Dao
interface UserDao {
    @Query("SELECT * FROM users")
    fun getAllUsers(): List<User>

    @Query("SELECT * FROM users WHERE login = :login AND password = :password LIMIT 1")
    fun authenticate(login: String, password: String): User?

    @Query("SELECT COUNT(*) FROM users")
    fun getUserCount(): Int

    @Insert
    fun insertUser(user: User): Long

    @Query("UPDATE users SET isAdmin = 1 WHERE id = :userId")
    fun makeAdmin(userId: Int)

    @Query("UPDATE users SET avatarPath = :path WHERE id = :userId")
    fun updateAvatar(userId: Int, path: String)
}
