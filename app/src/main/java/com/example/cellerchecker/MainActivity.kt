package com.example.cellerchecker

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.example.cellerchecker.service.TrackingService
import com.example.cellerchecker.ui.dashboard.DashboardScreen
import com.example.cellerchecker.ui.onboarding.OnboardingScreen
import com.example.cellerchecker.ui.theme.CellerCheckerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CellerCheckerTheme {
                var showOnboarding by remember { mutableStateOf(true) }

                if (showOnboarding) {
                    OnboardingScreen(
                        onPermissionsGranted = {
                            showOnboarding = false
                            startTrackingService()
                        }
                    )
                } else {
                    DashboardScreen()
                }
            }
        }
    }

    private fun startTrackingService() {
        val intent = Intent(this, TrackingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
