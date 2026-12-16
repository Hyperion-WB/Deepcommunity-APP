package top.deepcommunity.app.core.common

import android.content.Context
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val title: String) {
    FOLLOW_SYSTEM("跟随系统"),
    LIGHT("浅色模式"),
    DARK("深色模式")
}

object ThemeManager {
    private const val PREF_NAME = "deep_theme_prefs"
    private const val KEY_THEME_MODE = "key_theme_mode"
    private const val KEY_PRESET = "key_theme_preset"
    private const val KEY_ACCENT = "key_accent"
    private const val KEY_HAPTIC_ENABLED = "key_haptic_enabled"
    private const val KEY_GLYPH_MOTION_ENABLED = "key_glyph_motion_enabled"

    private val _themeMode = MutableStateFlow(AppThemeMode.FOLLOW_SYSTEM)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _preset = MutableStateFlow(AppThemePreset.CLASSIC)
    val preset: StateFlow<AppThemePreset> = _preset.asStateFlow()

    private val _accent = MutableStateFlow(AppAccent.INK)
    val accent: StateFlow<AppAccent> = _accent.asStateFlow()

    private val _hapticEnabled = MutableStateFlow(true)
    val hapticEnabled: StateFlow<Boolean> = _hapticEnabled.asStateFlow()

    private val _glyphMotionEnabled = MutableStateFlow(GLYPH_MOTION_DEFAULT)
    internal val glyphMotionEnabled: StateFlow<Boolean> = _glyphMotionEnabled.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val modeOrdinal = prefs.getInt(KEY_THEME_MODE, AppThemeMode.FOLLOW_SYSTEM.ordinal)
        _themeMode.value = AppThemeMode.entries.getOrElse(modeOrdinal) { AppThemeMode.FOLLOW_SYSTEM }
        _preset.value = AppThemePreset.fromKey(prefs.getString(KEY_PRESET, null))
        _accent.value = AppAccent.fromKey(prefs.getString(KEY_ACCENT, null))
        _hapticEnabled.value = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        _glyphMotionEnabled.value = prefs.getBoolean(KEY_GLYPH_MOTION_ENABLED, GLYPH_MOTION_DEFAULT)
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        _themeMode.value = mode
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME_MODE, mode.ordinal)
            .apply()
    }

    fun setPreset(context: Context, preset: AppThemePreset) {
        if (_preset.value == preset) return
        _preset.value = preset
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PRESET, preset.key).apply()
    }

    fun setAccent(context: Context, accent: AppAccent) {
        _accent.value = accent
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT, accent.key)
            .apply()
    }

    fun setHapticEnabled(context: Context, enabled: Boolean) {
        _hapticEnabled.value = enabled
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAPTIC_ENABLED, enabled)
            .apply()
    }

    internal fun setGlyphMotionEnabled(context: Context, enabled: Boolean) {
        if (_glyphMotionEnabled.value == enabled) return
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_GLYPH_MOTION_ENABLED, enabled).apply()
        _glyphMotionEnabled.value = enabled
    }

    /**
     * 尊重用户全局触感开关的统一微震反馈方法
     */
    fun hapticIfEnabled(
        haptic: HapticFeedback,
        type: HapticFeedbackType = HapticFeedbackType.TextHandleMove
    ) {
        if (_hapticEnabled.value) {
            haptic.performHapticFeedback(type)
        }
    }
}
