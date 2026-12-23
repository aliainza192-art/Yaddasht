package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.NotesRepository
import com.example.data.UserPrefs
import com.example.ui.NotesViewModel
import com.example.ui.YadNegarApp
import com.example.ui.theme.YadNegarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YadNegarTheme {
                val vm: NotesViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            NotesViewModel(
                                repository = NotesRepository(app),
                                prefs = UserPrefs(app),
                                currentUserId = "local"
                            )
                        }
                    }
                )
                YadNegarApp(viewModel = vm, userDisplayName = "حساب محلی", userEmail = null)
            }
        }
    }
}
