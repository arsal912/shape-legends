package com.zunogen.shapelegends

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.zunogen.shapelegends.ui.theme.Zuno
import com.zunogen.shapelegends.ui.theme.ZunoColors
import com.zunogen.shapelegends.ui.theme.ZunoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZunoTheme {
                Box(Modifier.fillMaxSize().background(ZunoColors.surfaceBase), contentAlignment = Alignment.Center) {
                    Text("Shape Legends", style = Zuno.type.display, color = ZunoColors.textPrimary)
                }
            }
        }
    }
}
