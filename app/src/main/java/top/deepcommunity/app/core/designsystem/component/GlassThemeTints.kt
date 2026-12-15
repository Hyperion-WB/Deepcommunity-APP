package top.deepcommunity.app.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Keep transmission/opacity the same; tint only the material, not its white reflections. */
@Composable
internal fun themedGlassBody(plane: GlassPlane, dark: Boolean): Color {
    val palette = DeepTheme.extended
    val surface = MaterialTheme.colorScheme.surface
    return remember(plane, dark, palette.preset, palette.surfaceElevated, surface) {
        val neutral = glassNeutralBody(plane, dark)
        if (palette.preset == AppThemePreset.CLASSIC) neutral else {
            val tint = if (plane == GlassPlane.Sheet || plane == GlassPlane.Panel) surface
                else palette.surfaceElevated
            lerp(neutral, tint.copy(alpha = neutral.alpha), if (dark) .72f else .64f)
        }
    }
}
