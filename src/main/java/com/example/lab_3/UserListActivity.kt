package com.example.lab_3

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity

class UserListActivity : AppCompatActivity() {

    private val TAG = "UserListActivity"

    // Источник данных
    private val userList = ArrayList<String>()

    private lateinit var adapter: ArrayAdapter<String>

    private val avatars = intArrayOf(
        R.drawable.avatar_1,
        R.drawable.avatar_2,
        R.drawable.avatar_3
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_list)

        val listView = findViewById<ListView>(R.id.listViewUsers)
        val btnAdd = findViewById<Button>(R.id.btnAddUser)

        userList.add("Батайкин Дмитрий Викторович")
        userList.add("Володин Артем Павлович")

        adapter = object : ArrayAdapter<String>(this, R.layout.item_user, R.id.tvUserName, userList) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent)

                val imageView = view.findViewById<ImageView>(R.id.ivAvatar)

                val avatarResId = avatars[position % 3]

                imageView.setImageResource(avatarResId)

                return view
            }
        }

        listView.adapter = adapter

        // Обработка нажатия на элемент списка
        listView.setOnItemClickListener { parent, view, position, id ->
            Log.d(TAG, "Клик по пользователю: ${userList[position]}")
        }

        // Обработка кнопки добавления
        btnAdd.setOnClickListener {
            val newUser = "Новый пользователь ${userList.size + 1}"
            userList.add(newUser)

            adapter.notifyDataSetChanged()

            Log.d(TAG, "Добавлен новый пользователь в список")
        }
    }
}