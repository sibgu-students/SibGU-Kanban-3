package com.students.sibgukanban

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.students.sibgukanban.data.SupabaseApi
import com.students.sibgukanban.reminders.ReminderScheduler
import com.students.sibgukanban.ui.BoardViewModel
import com.students.sibgukanban.ui.KanbanApp
import com.students.sibgukanban.ui.KanbanViewModel

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: KanbanViewModel
    private lateinit var boardViewModel: BoardViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        val repository by lazy { SupabaseApi(appContext) }
        val factory = viewModelFactory {
            initializer {
                BoardViewModel(rooms = repository, tasks = repository, attachments = repository)
            }
            initializer {
                KanbanViewModel(
                    session = repository,
                    profiles = repository,
                    rooms = repository,
                    board = boardViewModel,
                ) { profile ->
                    if (profile == null) ReminderScheduler.clear(appContext)
                    else ReminderScheduler.applyProfile(appContext, profile)
                }
            }
        }
        val provider = ViewModelProvider(this, factory)
        boardViewModel = provider[BoardViewModel::class.java]
        viewModel = provider[KanbanViewModel::class.java]
        viewModel.start(intent.data)
        setContent { KanbanApp(viewModel, boardViewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.acceptRecoveryLink(intent.data)
    }
}
