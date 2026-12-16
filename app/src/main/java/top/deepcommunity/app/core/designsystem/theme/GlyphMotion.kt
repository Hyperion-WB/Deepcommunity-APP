package top.deepcommunity.app.core.designsystem.theme

import androidx.compose.runtime.compositionLocalOf
import top.deepcommunity.app.core.common.GLYPH_MOTION_DEFAULT

/** Only additional icon articulation. Shell transitions and standard touch feedback are separate. */
internal val LocalGlyphMotionEnabled = compositionLocalOf { GLYPH_MOTION_DEFAULT }
