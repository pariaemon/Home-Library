package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.LibraryRootApp
import com.example.ui.theme.SanchaitaLibraryTheme
import com.example.ui.viewmodel.LibraryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SanchaitaLibraryApp
        val viewModelFactory = LibraryViewModel.Factory(app.container.repository)

        setContent {
            val viewModel: LibraryViewModel = viewModel(factory = viewModelFactory)
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            SanchaitaLibraryTheme(themeMode = themeMode) {
                LibraryRootApp(viewModel = viewModel)
            }
        }
    }
}
