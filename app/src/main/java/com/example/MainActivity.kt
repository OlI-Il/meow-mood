package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.CatAssessScreen
import com.example.ui.theme.FelineSenseTheme
import com.example.viewmodel.CatAssessViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FelineSenseTheme {
                val assessViewModel: CatAssessViewModel = viewModel()
                CatAssessScreen(viewModel = assessViewModel)
            }
        }
    }
}
