package com.ujuary.AlarmShiftku

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

object ThemeColorManager {
    private const val PREFS_NAME = "workalarm_theme_prefs"
    private const val KEY_THEME_COLOR = "theme_accent_color"
    private const val KEY_LOGO_TINT_COLOR = "logo_tint_color"
    private const val KEY_TINT_LOGO_ENABLED = "logo_tint_enabled"

    // Hijau bawaan aplikasi
    val DEFAULT_GREEN = Color(0xFF16A34A)
    val DEFAULT_LOGO_TINT = Color(0xFF15803D)

    fun getThemeColor(context: Context): Color {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val argb = prefs.getInt(KEY_THEME_COLOR, DEFAULT_GREEN.toArgb())
        return Color(argb)
    }

    fun setThemeColor(context: Context, color: Color) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME_COLOR, color.toArgb())
            .apply()
    }

    fun getLogoTintColor(context: Context): Color {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val argb = prefs.getInt(KEY_LOGO_TINT_COLOR, DEFAULT_LOGO_TINT.toArgb())
        return Color(argb)
    }

    fun setLogoTintColor(context: Context, color: Color) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LOGO_TINT_COLOR, color.toArgb())
            .apply()
    }

    fun isLogoTintEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_TINT_LOGO_ENABLED, true)
    }

    fun setLogoTintEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TINT_LOGO_ENABLED, enabled)
            .apply()
    }

    fun resetToDefault(context: Context) {
        setThemeColor(context, DEFAULT_GREEN)
        setLogoTintColor(context, DEFAULT_LOGO_TINT)
        setLogoTintEnabled(context, true)
    }

    fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
        val hsv = floatArrayOf(
            ((hue % 360f) + 360f) % 360f,
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f)
        )
        return Color(AndroidColor.HSVToColor(hsv))
    }

    fun colorToHsv(color: Color): Triple<Float, Float, Float> {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        return Triple(hsv[0], hsv[1], hsv[2])
    }
}
