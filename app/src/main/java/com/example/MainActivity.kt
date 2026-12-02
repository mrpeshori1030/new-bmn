package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.BmnBackgroundService
import com.example.ui.BmnMainScreen
import com.example.ui.theme.HidayatBmnTheme
import com.example.viewmodel.BmnViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BmnViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        BmnBackgroundService.createNotificationChannels(this)
        viewModel.scannerEngine.attachActivityContext(this)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            // Request POST_NOTIFICATIONS runtime permission on Android 13+ for foreground/match alerts
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* Handled gracefully whether granted or denied */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(state.toastMessage) {
                val msg = state.toastMessage
                if (!msg.isNullOrBlank()) {
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    viewModel.clearToast()
                }
            }

            HidayatBmnTheme {
                BmnMainScreen(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.scannerEngine.attachActivityContext(this)
        viewModel.onActivityVisibilityChanged(true)
    }

    override fun onPause() {
        viewModel.onActivityVisibilityChanged(false)
        super.onPause()
    }

    override fun onDestroy() {
        viewModel.scannerEngine.detachActivityContext(applicationContext)
        super.onDestroy()
    }
}
