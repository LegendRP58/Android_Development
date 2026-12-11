package com.example.lab_1

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity

class RegistrationActivity : AppCompatActivity() {

    private val TAG = "RegistrationActivity"
    private lateinit var editName: EditText
    private lateinit var editEmail: EditText
    private lateinit var editAge: EditText
    private lateinit var editRegPassword: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.registration_activity)
        Log.d(TAG, "onCreate вызван")

        editName = findViewById(R.id.editName)
        editEmail = findViewById(R.id.editEmail)
        editAge = findViewById(R.id.editAge)
        editRegPassword = findViewById(R.id.editRegPassword)

        if (savedInstanceState != null) {
            editName.setText(savedInstanceState.getString("name_key"))
            editEmail.setText(savedInstanceState.getString("email_key"))
            editAge.setText(savedInstanceState.getString("age_key"))
            editRegPassword.setText(savedInstanceState.getString("reg_pass_key"))
        }

        findViewById<Button>(R.id.btnSubmit).setOnClickListener {
            val name = editName.text.toString()
            val email = editEmail.text.toString()
            val age = editAge.text.toString()

            Log.d("Registration", "Передаем в Меню: Имя=$name, Email=$email, Возраст=$age")

            val intent = Intent(this, MenuActivity::class.java)

            intent.putExtra("USER_NAME", name)
            intent.putExtra("USER_EMAIL", email)
            intent.putExtra("USER_AGE", age)

            startActivity(intent)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("name_key", editName.text.toString())
        outState.putString("email_key", editEmail.text.toString())
        outState.putString("age_key", editAge.text.toString())
        outState.putString("reg_pass_key", editRegPassword.text.toString())
    }

    // Методы жизненного цикла для логирования
    override fun onStart() { super.onStart(); Log.d(TAG, "onStart вызван") }
    override fun onResume() { super.onResume(); Log.d(TAG, "onResume вызван") }
    override fun onPause() { super.onPause(); Log.d(TAG, "onPause вызван") }
    override fun onStop() { super.onStop(); Log.d(TAG, "onStop вызван") }
    override fun onDestroy() { super.onDestroy(); Log.d(TAG, "onDestroy вызван") }
    override fun onRestart() { super.onRestart(); Log.d(TAG, "onRestart вызван") }
}