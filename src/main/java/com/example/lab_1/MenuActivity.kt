package com.example.lab_1

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MenuActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.menu_activity)

        // Старт
        findViewById<Button>(R.id.btnStart).setOnClickListener {
            startActivity(Intent(this, WelcomeActivity::class.java))
        }

        // Профиль
        findViewById<Button>(R.id.btnProfile).setOnClickListener {
            val intentToProfile = Intent(this, ProfileActivity::class.java)

            val name = intent.getStringExtra("USER_NAME")
            val email = intent.getStringExtra("USER_EMAIL")
            val age = intent.getStringExtra("USER_AGE")

            intentToProfile.putExtra("USER_NAME", name)
            intentToProfile.putExtra("USER_EMAIL", email)
            intentToProfile.putExtra("USER_AGE", age)

            startActivity(intentToProfile)
        }

        // Настройки
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Сообщить о проблеме
        findViewById<Button>(R.id.btnReport).setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:+79991234567")
            }
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                Toast.makeText(this, "Приложение для звонков не найдено!", Toast.LENGTH_SHORT).show()
                Log.e("MenuActivity", "Нет приложения для совершения звонка")
            }
        }

        // Выход
        findViewById<Button>(R.id.btnMenuExit).setOnClickListener {
            startActivity(Intent(this, WelcomeActivity::class.java))
        }
    }
}