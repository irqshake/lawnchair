/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.theme.ThemeProvider
import app.lawnchair.ui.preferences.components.ThemeChoice
import app.lawnchair.wallpaper.WallpaperManagerCompat
import com.android.launcher3.Utilities
import java.util.WeakHashMap

@Composable
fun LawnchairTheme(
    darkTheme: Boolean = isSelectedThemeDark,
    content: @Composable () -> Unit,
) {
    val colorScheme = getColorScheme(darkTheme = darkTheme)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
        shapes = Shapes,
    )
}

private data class EdgeToEdgeStyle(
    val darkTheme: Boolean,
    val scrimColor: Int,
    val contentColor: Int,
)

private val appliedEdgeToEdgeStyles = WeakHashMap<ComponentActivity, EdgeToEdgeStyle>()

/**
 * Applies the initial edge-to-edge configuration synchronously from [ComponentActivity.onCreate].
 * Calling this before `setContent` avoids a second insets-controller transaction on the first frame,
 * while [EdgeToEdge] keeps the system bar styles in sync with theme changes after startup.
 */
fun ComponentActivity.configureEdgeToEdge() {
    configureEdgeToEdge(resolveSelectedThemeDark(this))
}

fun ComponentActivity.configureEdgeToEdge(darkTheme: Boolean) {
    val colorScheme = ThemeProvider.INSTANCE.get(this).composeColorScheme(darkTheme)
    val style = EdgeToEdgeStyle(
        darkTheme = darkTheme,
        scrimColor = colorScheme.surface.copy(alpha = 0.95f).toArgb(),
        contentColor = colorScheme.onSurface.toArgb(),
    )
    applyEdgeToEdgeStyle(style)
}

private fun ComponentActivity.applyEdgeToEdgeStyle(style: EdgeToEdgeStyle) {
    appliedEdgeToEdgeStyles[this] = style
    val statusBarStyle = SystemBarStyle.auto(
        Color.TRANSPARENT,
        Color.TRANSPARENT,
        detectDarkMode = { style.darkTheme },
    )

    val navigationBarStyle = if (!style.darkTheme) {
        SystemBarStyle.light(style.scrimColor, style.contentColor)
    } else {
        SystemBarStyle.dark(style.scrimColor)
    }

    enableEdgeToEdge(
        statusBarStyle = statusBarStyle,
        navigationBarStyle = navigationBarStyle,
    )
}

fun resolveSelectedThemeDark(context: Context): Boolean {
    val themeChoice = PreferenceManager.getInstance(context).launcherTheme.get()
    return when (themeChoice) {
        ThemeChoice.LIGHT -> false

        ThemeChoice.DARK -> true

        else -> if (Utilities.ATLEAST_P) {
            val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            nightMode == Configuration.UI_MODE_NIGHT_YES
        } else {
            WallpaperManagerCompat.INSTANCE.get(context).supportsDarkTheme
        }
    }
}

@Composable
fun ComponentActivity.EdgeToEdge() {
    val darkTheme = isSelectedThemeDark
    val scrimColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f).toArgb()
    val contentColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val style = EdgeToEdgeStyle(
        darkTheme = darkTheme,
        scrimColor = scrimColor,
        contentColor = contentColor,
    )
    val activity = this

    LaunchedEffect(style) {
        if (appliedEdgeToEdgeStyles[activity] != style) {
            activity.applyEdgeToEdgeStyle(style)
        }
    }
}

@Composable
fun getColorScheme(darkTheme: Boolean): ColorScheme {
    if (LocalInspectionMode.current) return getPreviewColorScheme(darkTheme)

    val context = LocalContext.current
    val preferenceManager2 = preferenceManager2()
    val accentColor by preferenceManager2.accentColor.asState()
    val colorStyle by preferenceManager2.colorStyle.asState()

    val colorScheme = remember(accentColor, colorStyle.style, darkTheme) {
        ThemeProvider.INSTANCE.get(context).composeColorScheme(darkTheme)
    }

    return colorScheme
}

private fun getPreviewColorScheme(darkTheme: Boolean) = if (darkTheme) {
    darkColorScheme()
} else {
    lightColorScheme()
}

val isSelectedThemeDark: Boolean
    @Composable get() {
        if (LocalInspectionMode.current) return isAutoThemeDark

        val themeChoice by preferenceManager().launcherTheme.observeAsState()
        return when (themeChoice) {
            ThemeChoice.LIGHT -> false
            ThemeChoice.DARK -> true
            else -> isAutoThemeDark
        }
    }

val isAutoThemeDark: Boolean @Composable get() = when {
    Utilities.ATLEAST_P -> isSystemInDarkTheme()
    else -> wallpaperSupportsDarkTheme
}

val wallpaperSupportsDarkTheme: Boolean
    @Composable get() {
        val wallpaperManager = WallpaperManagerCompat.INSTANCE.get(LocalContext.current)
        var supportsDarkTheme by remember { mutableStateOf(wallpaperManager.supportsDarkTheme) }

        DisposableEffect(wallpaperManager) {
            val listener = object : WallpaperManagerCompat.OnColorsChangedListener {
                override fun onColorsChanged() {
                    supportsDarkTheme = wallpaperManager.supportsDarkTheme
                }
            }
            wallpaperManager.addOnChangeListener(listener)
            onDispose { wallpaperManager.removeOnChangeListener(listener) }
        }
        return supportsDarkTheme
    }
