package com.pasa.pm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pasa.pm.ui.PasaPmRoot
import com.pasa.pm.ui.PmViewModel
import com.pasa.pm.ui.theme.PasaPmTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PasaPmApp
        setContent {
            PasaPmTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    val viewModel: PmViewModel = viewModel(factory = PmViewModel.Factory(app.repository))
                    PasaPmRoot(viewModel = viewModel, settings = app.settings)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Автостатусы обновляются во ViewModel при открытии и по таймеру.
    }
}
