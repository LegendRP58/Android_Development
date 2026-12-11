package com.example.lab_1

import android.os.Bundle
import android.widget.TextView
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class ProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.profile_activity)

        val tvName = findViewById<TextView>(R.id.tvName)
        val tvEmail = findViewById<TextView>(R.id.tvEmail)
        val tvAge = findViewById<TextView>(R.id.tvAge)
        val btnBack = findViewById<Button>(R.id.btnBackToMenu)

        btnBack.setOnClickListener {
            finish()
        }

        if (savedInstanceState != null) {

            tvName.text = savedInstanceState.getString("saved_name") ?: "Имя: Не указано"
            tvEmail.text = savedInstanceState.getString("saved_email") ?: "Email: Не указано"
            tvAge.text = savedInstanceState.getString("saved_age") ?: "Возраст: Не указано"
        } else {

            val name = intent.getStringExtra("USER_NAME") ?: "Не указано"
            val email = intent.getStringExtra("USER_EMAIL") ?: "Не указано"
            val age = intent.getStringExtra("USER_AGE") ?: "Не указано"

            tvName.text = "Имя: $name"
            tvEmail.text = "Email: $email"
            tvAge.text = "Возраст: $age"
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putString("saved_name", findViewById<TextView>(R.id.tvName).text.toString())
        outState.putString("saved_email", findViewById<TextView>(R.id.tvEmail).text.toString())
        outState.putString("saved_age", findViewById<TextView>(R.id.tvAge).text.toString())
    }
}