package com.fatix.arti

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.fatix.arti.data.AppSettings
import com.fatix.arti.navigation.AppRoot
import com.fatix.arti.ui.theme.FatiXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FatiXApp).container
        setContent {
            val s by container.settings.settings.collectAsState(initial = AppSettings())
            val dark = when (s.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            FatiXTheme(dark) { AppRoot() }
        }
    }
}
