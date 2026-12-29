package com.rudyscoggins.intervaltimer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

object PhaseColors {
    val WarmupBgLight = Color(0xFFFEF3C7)
    val WarmupFgLight = Color(0xFF92400E)
    val WarmupAccent = Color(0xFFF59E0B)

    val ExerciseBgLight = Color(0xFFFFEDD5)
    val ExerciseFgLight = Color(0xFF9A3412)
    val ExerciseAccent = Color(0xFFEA580C)

    val RestBgLight = Color(0xFFDBEAFE)
    val RestFgLight = Color(0xFF1E40AF)
    val RestAccent = Color(0xFF2563EB)

    val FinishedBgLight = Color(0xFFDCFCE7)
    val FinishedFgLight = Color(0xFF166534)
    val FinishedAccent = Color(0xFF16A34A)
}

private val FallbackLightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    secondary = Color(0xFFEA580C),
    onSecondary = Color.White
)

private val FallbackDarkColors = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF1E1B4B),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF431407)
)

@Composable
fun IntervalTimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
