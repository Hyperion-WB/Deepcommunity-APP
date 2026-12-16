package top.deepcommunity.app.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.deepcommunity.app.core.common.AppAccent

// Ink and porcelain remain neutral under every accent.
val LightBackground = Color(0xFFF3F3F3)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFE7E7E7)
val LightBorder = Color(0x16000000)
val LightTextPrimary = Color(AppAccent.INK.argb(dark = false))
val LightTextSecondary = Color(0xFF4D4D4D)
val LightTextTertiary = Color(0xFF606060)
val LightGlassBackground = Color(0xDEFFFFFF)
val LightGlassBorder = Color(0x30000000)

val DarkBackground = Color(0xFF0D0D0D)
val DarkSurface = Color(0xFF1B1B1B)
val DarkSurfaceElevated = Color(0xFF2B2B2B)
val DarkBorder = Color(0x28FFFFFF)
val DarkTextPrimary = Color(AppAccent.INK.argb(dark = true))
val DarkTextSecondary = Color(0xFFD7D7D7)
val DarkTextTertiary = Color(0xFFB3B3B3)
val DarkGlassBackground = Color(0xDF252525)
val DarkGlassBorder = Color(0x4FFFFFFF)

// 语义点缀色（仅用于状态变化，不用于大面积铺底）
val AccentLike = Color(0xFFE84040)       // 点赞红
val AccentCollect = Color(0xFFF0A500)    // 收藏金
val AccentOnline = Color(0xFF34C759)     // 在线绿 (iOS 风格)
// Keep notification actions blue in the original theme; follow a custom accent otherwise.
val AccentLink: Color
    @Composable get() {
        val palette = DeepTheme.extended
        val link = if (palette.accent == AppAccent.INK) AppAccent.OCEAN else palette.accent
        return Color(link.argb(palette.dark))
    }
val AccentError = Color(0xFFFF453A)      // 错误提示
val CodeBackground = Color(0xFF1E1E1E)   // 代码块统一深色
