package com.example.lab_5

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users")
    fun getAllUsers(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE login = :login AND password = :password LIMIT 1")
    suspend fun authenticate(login: String, password: String): User?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUserCount(): Int

    @Insert
    suspend fun insertUser(user: User)

    @Query("UPDATE users SET isAdmin = 1 WHERE id = :userId")
    suspend fun makeAdmin(userId: Int)
}