package com.cihat.egitim.lottieanimation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.cihat.egitim.lottieanimation.domain.model.ThemeMode
import com.cihat.egitim.lottieanimation.ui.AppRoot
import com.cihat.egitim.lottieanimation.ui.theme.LottieAnimationTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as LottieApplication).container
        val savedTheme = container.settings.themeMode.stateIn(lifecycleScope, SharingStarted.Eagerly, null)
        setContent {
            // Nothing is drawn until the saved theme is known, so a dark app does not flash white.
            val saved by savedTheme.collectAsStateWithLifecycle()
            val themeMode = saved ?: return@setContent
            val dark = themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LottieAnimationTheme(themeMode = themeMode) { AppRoot(container) }
        }
    }
}
