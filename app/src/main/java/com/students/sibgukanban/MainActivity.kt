package com.students.sibgukanban

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.students.sibgukanban.data.SupabaseApi
import com.students.sibgukanban.ui.AppState
import com.students.sibgukanban.ui.KanbanApp

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState
    private var openedIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = AppState(SupabaseApi(applicationContext))
        openedIntent = intent
        setContent { KanbanApp(state, openedIntent) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openedIntent = intent
    }
}
