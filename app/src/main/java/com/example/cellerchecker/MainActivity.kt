package com.example.cellerchecker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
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
                        // Tracking is started manually from the dashboard's START button
                        onPermissionsGranted = { showOnboarding = false }
                    )
                } else {
                    DashboardScreen()
                }
            }
        }
    }
}
