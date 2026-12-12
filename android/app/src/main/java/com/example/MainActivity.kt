package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SessionState
import com.example.ui.QuizMasterApp
import com.example.ui.theme.QuizMasterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as QuizMasterApplication).container
        setContent {
            val session by container.repository.sessionFlow.collectAsStateWithLifecycle(
                initialValue = SessionState()
            )
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !session.isDarkTheme && session.isLoggedIn
                    controller.isAppearanceLightNavigationBars = !session.isDarkTheme
                }
            }
            QuizMasterTheme(darkTheme = session.isDarkTheme) {
                QuizMasterApp(container = container)
            }
        }
    }
}
