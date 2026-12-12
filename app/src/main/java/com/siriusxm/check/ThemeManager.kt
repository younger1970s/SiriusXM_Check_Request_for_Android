package com.siriusxm.check

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

data class AppTheme(
    val name: String,
    val background: Color,
    val surface: Color,
    val primary: Color,
    val secondary: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

object Themes {
    val ClassicBlue = AppTheme(
        name = "Classic SiriusXM Blue",
        background = Color(0xFFF0F4F8),
        surface = Color(0xFFFFFFFF),
        primary = Color(0xFF0055A5),
        secondary = Color(0xFFFF6600),
        textPrimary = Color(0xFF1E293B),
        textSecondary = Color(0xFF64748B)
    )

    val DarkObsidian = AppTheme(
        name = "Dark Obsidian Neon",
        background = Color(0xFF0F172A),
        surface = Color(0xFF1E293B),
        primary = Color(0xFF38BDF8),
        secondary = Color(0xFFA855F7),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8)
    )

    val CyberpunkRed = AppTheme(
        name = "Cyberpunk Red",
        background = Color(0xFF120505),
        surface = Color(0xFF260A0A),
        primary = Color(0xFFEF4444),
        secondary = Color(0xFFFBBF24),
        textPrimary = Color(0xFFFEF2F2),
        textSecondary = Color(0xFFFCA5A5)
    )

    val SunsetGold = AppTheme(
        name = "Sunset Gold",
        background = Color(0xFFFFFBEB),
        surface = Color(0xFFFEF3C7),
        primary = Color(0xFFD97706),
        secondary = Color(0xFF451A03),
        textPrimary = Color(0xFF78350F),
        textSecondary = Color(0xFFB45309)
    )

    val EmeraldGreen = AppTheme(
        name = "Emerald Green",
        background = Color(0xFFF0FDF4),
        surface = Color(0xFFFFFFFF),
        primary = Color(0xFF059669),
        secondary = Color(0xFF10B981),
        textPrimary = Color(0xFF064E3B),
        textSecondary = Color(0xFF047857)
    )

    val NeonBlueBlack = AppTheme(
        name = "Neon Blue & Black",
        background = Color(0xFF000000),
        surface = Color(0xFF0A121E),
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFF2979FF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF80D8FF)
    )

    val NeonGreenBlack = AppTheme(
        name = "Neon Green & Black",
        background = Color(0xFF000000),
        surface = Color(0xFF0A1F12),
        primary = Color(0xFF00FF66),
        secondary = Color(0xFF00E676),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFB9F6CA)
    )

    val allThemes = listOf(ClassicBlue, DarkObsidian, CyberpunkRed, SunsetGold, EmeraldGreen, NeonBlueBlack, NeonGreenBlack)
}

enum class FontType(val displayName: String, val fontFamily: FontFamily) {
    DEFAULT("Default Sans", FontFamily.Default),
    MONOSPACE("Monospace Standard", FontFamily.Monospace),
    SERIF("Serif Classic", FontFamily.Serif),
    SANS_SERIF("Clean Sans", FontFamily.SansSerif),
    CURSIVE("Cursive / Handwriting", FontFamily.Cursive),
    CASUAL("Casual Script", FontFamily(Typeface.create("casual", Typeface.NORMAL))),
    SANS_CONDENSED("Sans Condensed", FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))),
    SANS_MEDIUM("Sans Medium", FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL))),
    SANS_LIGHT("Sans Light", FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))),
    SANS_THIN("Sans Thin", FontFamily(Typeface.create("sans-serif-thin", Typeface.NORMAL))),
    SANS_BLACK("Sans Heavy / Black", FontFamily(Typeface.create("sans-serif-black", Typeface.BOLD))),
    SERIF_MONO("Serif Monospace", FontFamily(Typeface.create("serif-monospace", Typeface.NORMAL))),
    MONO_BOLD("Monospace Bold", FontFamily(Typeface.create("monospace", Typeface.BOLD))),
    SERIF_BOLD("Serif Bold", FontFamily(Typeface.create("serif", Typeface.BOLD)))
}

object SettingsPreferences {
    private const val PREFS_NAME = "sxm_settings"
    private const val KEY_THEME_INDEX = "theme_index"
    private const val KEY_FONT_TYPE = "font_type"
    private const val KEY_BUTTON_FONT_SIZE = "button_font_size"
    private const val KEY_VERBOSE = "verbose_debugging"
    private const val KEY_BUTTONS_OFFSET_X = "buttons_offset_x"
    private const val KEY_BUTTONS_OFFSET_Y = "buttons_offset_y"
    private const val KEY_HISTORY_OFFSET_X = "history_offset_x"
    private const val KEY_HISTORY_OFFSET_Y = "history_offset_y"
    private const val KEY_CHECK_OFFSET_X = "check_offset_x"
    private const val KEY_CHECK_OFFSET_Y = "check_offset_y"
    private const val KEY_CHECK_WIDTH = "check_width"
    private const val KEY_CHECK_HEIGHT = "check_height"
    private const val KEY_SIGNAL_OFFSET_X = "signal_offset_x"
    private const val KEY_SIGNAL_OFFSET_Y = "signal_offset_y"
    private const val KEY_SIGNAL_WIDTH = "signal_width"
    private const val KEY_SIGNAL_HEIGHT = "signal_height"
    private const val KEY_ANIMATE_GRADIENT = "animate_button_gradient"
    private const val KEY_CARD_OFFSET_X = "card_offset_x"
    private const val KEY_CARD_OFFSET_Y = "card_offset_y"
    private const val KEY_CARD_WIDTH = "card_width"
    private const val KEY_CARD_HEIGHT = "card_height"

    fun saveTheme(context: Context, index: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt(KEY_THEME_INDEX, index).apply()
    }

    fun loadThemeIndex(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_THEME_INDEX, 0)
    }

    fun saveFontType(context: Context, fontName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_FONT_TYPE, fontName).apply()
    }

    fun loadFontType(context: Context): FontType {
        val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_FONT_TYPE, FontType.DEFAULT.name)
        return try {
            FontType.valueOf(name ?: FontType.DEFAULT.name)
        } catch (e: Exception) {
            FontType.DEFAULT
        }
    }

    fun saveButtonFontSize(context: Context, size: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putFloat(KEY_BUTTON_FONT_SIZE, size).apply()
    }

    fun loadButtonFontSize(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getFloat(KEY_BUTTON_FONT_SIZE, 14f)
    }

    fun saveVerbose(context: Context, verbose: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_VERBOSE, verbose).apply()
    }

    fun loadVerbose(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_VERBOSE, false)
    }

    fun saveButtonsOffset(context: Context, x: Float, y: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_BUTTONS_OFFSET_X, x)
            .putFloat(KEY_BUTTONS_OFFSET_Y, y)
            .apply()
    }

    fun loadButtonsOffset(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Offset(prefs.getFloat(KEY_BUTTONS_OFFSET_X, 0f), prefs.getFloat(KEY_BUTTONS_OFFSET_Y, 0f))
    }

    fun saveHistoryOffset(context: Context, x: Float, y: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_HISTORY_OFFSET_X, x)
            .putFloat(KEY_HISTORY_OFFSET_Y, y)
            .apply()
    }

    fun loadHistoryOffset(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Offset(prefs.getFloat(KEY_HISTORY_OFFSET_X, 0f), prefs.getFloat(KEY_HISTORY_OFFSET_Y, 0f))
    }

    fun saveCheckButtonState(context: Context, x: Float, y: Float, width: Float, height: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_CHECK_OFFSET_X, x)
            .putFloat(KEY_CHECK_OFFSET_Y, y)
            .putFloat(KEY_CHECK_WIDTH, width)
            .putFloat(KEY_CHECK_HEIGHT, height)
            .apply()
    }

    fun loadCheckButtonOffset(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Offset(prefs.getFloat(KEY_CHECK_OFFSET_X, 0f), prefs.getFloat(KEY_CHECK_OFFSET_Y, 0f))
    }

    fun loadCheckButtonSize(context: Context): Pair<Float, Float> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getFloat(KEY_CHECK_WIDTH, 160f), prefs.getFloat(KEY_CHECK_HEIGHT, 80f))
    }

    fun saveSignalButtonState(context: Context, x: Float, y: Float, width: Float, height: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_SIGNAL_OFFSET_X, x)
            .putFloat(KEY_SIGNAL_OFFSET_Y, y)
            .putFloat(KEY_SIGNAL_WIDTH, width)
            .putFloat(KEY_SIGNAL_HEIGHT, height)
            .apply()
    }

    fun loadSignalButtonOffset(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Offset(prefs.getFloat(KEY_SIGNAL_OFFSET_X, 0f), prefs.getFloat(KEY_SIGNAL_OFFSET_Y, 0f))
    }

    fun loadSignalButtonSize(context: Context): Pair<Float, Float> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getFloat(KEY_SIGNAL_WIDTH, 160f), prefs.getFloat(KEY_SIGNAL_HEIGHT, 80f))
    }

    fun saveAnimateGradient(context: Context, animate: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_ANIMATE_GRADIENT, animate).apply()
    }

    fun loadAnimateGradient(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_ANIMATE_GRADIENT, true)
    }

    fun saveCardState(context: Context, x: Float, y: Float, width: Float, height: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_CARD_OFFSET_X, x)
            .putFloat(KEY_CARD_OFFSET_Y, y)
            .putFloat(KEY_CARD_WIDTH, width)
            .putFloat(KEY_CARD_HEIGHT, height)
            .apply()
    }

    fun loadCardOffset(context: Context): Offset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Offset(prefs.getFloat(KEY_CARD_OFFSET_X, 0f), prefs.getFloat(KEY_CARD_OFFSET_Y, 0f))
    }

    fun loadCardSize(context: Context): Pair<Float, Float> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getFloat(KEY_CARD_WIDTH, 360f), prefs.getFloat(KEY_CARD_HEIGHT, 110f))
    }

    fun exportSettings(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val allEntries = prefs.all
        val gson = com.google.gson.Gson()
        return gson.toJson(allEntries)
    }

    fun importSettings(context: Context, jsonString: String): Boolean {
        return try {
            val gson = com.google.gson.Gson()
            val type = object : com.google.gson.reflect.TypeToken<Map<String, Any>>() {}.type
            val map: Map<String, Any> = gson.fromJson(jsonString, type)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            editor.clear()
            for ((key, value) in map) {
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is String -> editor.putString(key, value)
                }
            }
            editor.apply()
            true
        } catch (e: Exception) {
            false
        }
    }
}
