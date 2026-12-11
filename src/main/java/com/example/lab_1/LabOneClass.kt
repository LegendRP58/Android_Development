package com.example.lab_1

import android.app.Activity
import android.os.Bundle
import android.util.Log

class LabOneClass : Activity() {
    companion object {
        private const val TAG = "LabOneClass"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "$TAG onCreate")
        setContentView(R.layout.activity_helloact)
    }
}