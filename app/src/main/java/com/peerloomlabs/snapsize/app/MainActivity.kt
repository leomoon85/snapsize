package com.peerloomlabs.snapsize.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.peerloomlabs.snapsize.app.monetization.AdsManager
import com.peerloomlabs.snapsize.app.navigation.AppNavigation
import com.peerloomlabs.snapsize.app.ui.theme.SnapSizeTheme
import com.peerloomlabs.snapsize.app.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdsManager.initialize(this)
        enableEdgeToEdge()
        setContent {
            val editorViewModel: EditorViewModel = viewModel()
            val settings by editorViewModel.userSettings.collectAsStateWithLifecycle()

            SnapSizeTheme(themeMode = settings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(viewModel = editorViewModel)
                }
            }
        }
    }
}
