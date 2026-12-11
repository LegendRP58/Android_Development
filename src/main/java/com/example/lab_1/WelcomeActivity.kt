package com.example.lab_1

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity

class WelcomeActivity : AppCompatActivity() {

    private val TAG = "WelcomeActivity"
    private lateinit var editLogin: EditText
    private lateinit var editPassword: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.welcome_activity)
        Log.d(TAG, "onCreate вызван")

        editLogin = findViewById(R.id.editLogin)
        editPassword = findViewById(R.id.editPassword)

        // Восстановление состояния
        if (savedInstanceState != null) {
            editLogin.setText(savedInstanceState.getString("login_key"))
            editPassword.setText(savedInstanceState.getString("pass_key"))
        }

        // Кнопка "Вход" -> Menu
        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }

        // Кнопка "Регистрация" -> Registration
        findViewById<Button>(R.id.btnRegister).setOnClickListener {
            startActivity(Intent(this, RegistrationActivity::class.java))
        }

        // Кнопка "Выход"
        findViewById<Button>(R.id.btnExit).setOnClickListener {
            finish()
        }
    }

    // Сохранение состояния при повороте (пункт 3)
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("login_key", editLogin.text.toString())
        outState.putString("pass_key", editPassword.text.toString())
    }

    // Логирование жизненного цикла (пункт 4)
    override fun onStart() { super.onStart(); Log.d(TAG, "onStart вызван") }
    override fun onResume() { super.onResume(); Log.d(TAG, "onResume вызван") }
    override fun onPause() { super.onPause(); Log.d(TAG, "onPause вызван") }
    override fun onStop() { super.onStop(); Log.d(TAG, "onStop вызван") }
    override fun onDestroy() { super.onDestroy(); Log.d(TAG, "onDestroy вызван") }
    override fun onRestart() { super.onRestart(); Log.d(TAG, "onRestart вызван") }
}