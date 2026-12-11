package com.example.lab_3

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity

class RegistrationActivity : AppCompatActivity() {

    private val TAG = "RegistrationActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registration)

        val btnSelectAvatar = findViewById<Button>(R.id.btnSelectAvatar)
        val imageAvatar = findViewById<ImageView>(R.id.imageAvatar)
        val radioGroup = findViewById<RadioGroup>(R.id.radioGroupGender)

        // Обработка клика по кнопке выбора аватара
        btnSelectAvatar.setOnClickListener {
            Log.d(TAG, "Нажата кнопка выбора аватара.")
        }

        // Обработка клика по самому изображению аватара
        imageAvatar.setOnClickListener {
            Log.d(TAG, "Нажатие по изображению аватара.")
        }

        // Обработка выбора пола
        radioGroup.setOnCheckedChangeListener { group, checkedId ->
            val selectedRadioButton = findViewById<RadioButton>(checkedId)
            Log.d(TAG, "Выбран пол: ${selectedRadioButton.text}")
        }
    }
}