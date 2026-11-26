package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.ui.navigation.BatTrackRootNav
import com.example.ui.theme.BatTrackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as BatTrackApplication
        setContent {
            val prefs by app.preferences.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            BatTrackTheme(
                darkTheme = darkTheme,
                dynamicColor = prefs.dynamicColorEnabled,
                colorPalette = prefs.colorPalette
            ) {
                BatTrackRootNav(
                    repository = app.repository,
                    appPreferences = app.preferences,
                    prefs = prefs
                )
            }
        }
    }
}
