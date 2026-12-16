package top.deepcommunity.app.core.common

internal const val GLYPH_MOTION_DEFAULT = false

internal fun glyphMotionAllowed(optedIn: Boolean, deviceAllowsMotion: Boolean): Boolean =
    optedIn && deviceAllowsMotion
