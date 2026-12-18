package top.deepcommunity.app.core.designsystem.component

import androidx.compose.ui.graphics.Color

/** The material substrate stays neutral; theme color lives on a control's optical face. */
internal fun themedGlassBody(plane: GlassPlane, dark: Boolean): Color =
    glassNeutralBody(plane, dark)
