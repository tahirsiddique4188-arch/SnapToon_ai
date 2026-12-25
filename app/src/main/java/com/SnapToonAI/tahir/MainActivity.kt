package com.SnapToonAI.tahir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.SnapToonAI.tahir.ui.SnapToonApp
import com.SnapToonAI.tahir.ui.SnapToonViewModel
import com.SnapToonAI.tahir.ui.theme.SnapToonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SnapToonTheme {
                val vm: SnapToonViewModel = viewModel()
                SnapToonApp(viewModel = vm)
            }
        }
    }
}
