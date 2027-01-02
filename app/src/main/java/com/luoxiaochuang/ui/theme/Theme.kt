package com.luoxiaochuang.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.ThemeMode

/**
 * 落·小窗 theme.
 *
 * The whole palette is derived from [seedColor] (FlClash red by default), with a
 * fixed neutral canvas. On Android 12+ [dynamicColor] switches the accent roles
 * to the wallpaper-derived Material You scheme; [pureBlack] turns dark surfaces
 * true black. The status/navigation bar icon appearance follows the resolved
 * light/dark mode.
 */
@Composable
fun LuoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    seedColor: Int = LuoPreferences.DEFAULT_THEME_COLOR,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val view = LocalView.current

    // Dynamic schemes are @Composable reads, so resolve them before remembering;
    // the seed-derived schemes are pure functions of the remaining keys.
    val dynamicScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val colorScheme = remember(dynamicScheme, darkTheme, seedColor, pureBlack) {
        when {
            dynamicScheme != null -> {
                if (darkTheme && pureBlack) dynamicScheme.withPureBlack() else dynamicScheme
            }
            darkTheme -> luoDarkColorScheme(Color(seedColor), pureBlack)
            else -> luoLightColorScheme(Color(seedColor))
        }
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LuoTypography,
        shapes = LuoShapes,
        content = content,
    )
}
