package com.example.lab_5

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val login: String = "",
    val password: String = "",
    val fio: String = "",
    val date: String = "",
    val gender: String = "Мужской",
    val avatarRes: Int = R.drawable.avatar_1,
    val isAdmin: Boolean = false,
    // Путь к фото, снятому камерой (null - используется avatarRes из ресурсов)
    val avatarPath: String? = null
)