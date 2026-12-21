package de.wildschaden.app.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

private val LightNavScrim = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkNavScrim = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)

private val DarkColorScheme = darkColorScheme(
    primary = ForestGreenLight,
    onPrimary = Color(0xFF003828),
    primaryContainer = ForestGreenDark,
    onPrimaryContainer = ForestGreenContainerLight,
    secondary = HuntingOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF5D2A0C),
    onSecondaryContainer = HuntingOrangeContainerLight,
    tertiary = EarthBrownLight,
    tertiaryContainer = Color(0xFF3E321B),
    onTertiaryContainer = AmberContainerLight,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF33413C)
)

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = ForestGreenContainerLight,
    onPrimaryContainer = OnForestGreenContainerLight,
    secondary = HuntingOrange,
    onSecondary = Color.White,
    secondaryContainer = HuntingOrangeContainerLight,
    onSecondaryContainer = OnHuntingOrangeContainerLight,
    tertiary = ForestGreenDark,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight
)

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

@Composable
fun WildschadenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        // TopAppBar uses colorScheme.primary with colorScheme.onPrimary foreground;
        // match status bar icon brightness to onPrimary for legible contrast.
        val useLightStatusBarIcons = colorScheme.onPrimary.luminance() > 0.5f
        DisposableEffect(view, darkTheme, useLightStatusBarIcons) {
            val activity = view.context.findComponentActivity()
            activity?.enableEdgeToEdge(
                statusBarStyle = if (useLightStatusBarIcons) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        scrim = AndroidColor.TRANSPARENT,
                        darkScrim = AndroidColor.TRANSPARENT
                    )
                },
                navigationBarStyle = if (darkTheme) {
                    SystemBarStyle.dark(DarkNavScrim)
                } else {
                    SystemBarStyle.light(
                        scrim = LightNavScrim,
                        darkScrim = DarkNavScrim
                    )
                }
            )
            onDispose {}
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
