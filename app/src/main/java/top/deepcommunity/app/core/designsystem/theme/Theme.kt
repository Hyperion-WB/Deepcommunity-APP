package top.deepcommunity.app.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.ThemeManager

@Immutable
data class ExtendedColors(
    val glassBackground: Color,
    val glassBorder: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val surfaceElevated: Color,
    val border: Color,
    val dark: Boolean,
    val accent: AppAccent = AppAccent.INK
) {
    val accentStart: Color get() = Color(accent.argb(dark))
    val accentEnd: Color get() = Color(accent.endArgb(dark))
}

private val LightExtended = ExtendedColors(
    glassBackground = LightGlassBackground,
    glassBorder = LightGlassBorder,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    surfaceElevated = LightSurfaceElevated,
    border = LightBorder,
    dark = false
)

private val DarkExtended = ExtendedColors(
    glassBackground = DarkGlassBackground,
    glassBorder = DarkGlassBorder,
    textSecondary = DarkTextSecondary,
    textTertiary = DarkTextTertiary,
    surfaceElevated = DarkSurfaceElevated,
    border = DarkBorder,
    dark = true
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtended }

private val LightColorScheme = lightColorScheme(
    primary = LightTextPrimary,          // 纯黑
    onPrimary = LightBackground,         // 纯白
    primaryContainer = LightSurfaceElevated,
    onPrimaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTextPrimary,           // 纯白
    onPrimary = DarkBackground,          // 纯黑
    primaryContainer = DarkSurfaceElevated,
    onPrimaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder
)

/** Accent actions, links and selected states, never the reading surface or status colors. */
private fun ColorScheme.withAccent(accent: AppAccent, dark: Boolean): ColorScheme {
    if (accent == AppAccent.INK) return this
    val ink = Color(accent.argb(dark))
    val end = Color(accent.endArgb(dark))
    val tint = if (dark) 0.16f else 0.10f
    return copy(
        primary = ink,
        primaryContainer = ink.copy(alpha = tint).compositeOver(surface),
        onPrimaryContainer = ink,
        inversePrimary = Color(accent.argb(!dark)),
        secondary = end,
        onSecondary = onPrimary,
        secondaryContainer = end.copy(alpha = tint).compositeOver(surface),
        onSecondaryContainer = end
    )
}

@Composable
fun DeepCommunityTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val motionAllowed = rememberThemeMotionAllowed()
    val motion = rememberThemeTransition(dark = darkTheme, allowed = motionAllowed)
    val displayedDark = if (motionAllowed) motion.displayedDark else darkTheme
    val accent by ThemeManager.accent.collectAsState()
    // Rebuild once per preference change, not for scrolling or tab transition frames.
    val colorScheme = remember(displayedDark, accent) {
        val base = if (displayedDark) DarkColorScheme else LightColorScheme
        base.withAccent(accent, displayedDark)
    }
    val extendedColors = remember(displayedDark, accent) {
        val base = if (displayedDark) DarkExtended else LightExtended
        if (accent == AppAccent.INK) base else base.copy(
            accent = accent,
            glassBackground = lerp(base.glassBackground,
                colorScheme.primary.copy(alpha = base.glassBackground.alpha), 0.035f),
            glassBorder = lerp(base.glassBorder,
                colorScheme.secondary.copy(alpha = base.glassBorder.alpha), 0.20f)
        )
    }

    val view = LocalView.current
    val systemChromeDark = if (motionAllowed) motion.systemChromeDark else darkTheme
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !systemChromeDark
            controller.isAppearanceLightNavigationBars = !systemChromeDark
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalThemeTransition provides motion.takeIf { motionAllowed }
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = DeepCorners.Material) {
            Box(Modifier.fillMaxSize().themeChangeBlend()) { content() }
        }
    }
}

// 扩展快速访问
object DeepTheme {
    val extended: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current

    /** Remember per surface: a shader brush caches the last size it rendered at. */
    val accentBrush: Brush
        @Composable get() {
            val palette = extended
            return rememberAccentBrush(palette.accent, palette.dark)
        }
}

@Composable
internal fun rememberAccentBrush(accent: AppAccent, dark: Boolean): Brush = remember(accent, dark) {
    val start = Color(accent.argb(dark))
    if (accent.isGradient) Brush.linearGradient(listOf(start, Color(accent.endArgb(dark))))
    else SolidColor(start)
}
