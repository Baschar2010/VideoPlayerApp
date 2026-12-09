package com.baschar.videoplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colour tokens. Keeping every UI colour in one immutable set makes the light and dark
 * themes consistent and prevents a composable from accidentally hard-coding a dark-only value.
 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    val background: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val teal: Color,
    val tealDeep: Color,
    val onTeal: Color,
    val blue: Color,
    val pink: Color,
    val amber: Color,
    val red: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val outlineSoft: Color,
)

val DarkAppColors = AppColors(
    isDark = true,
    background = Color(0xFF0A0E14),
    surfaceLow = Color(0xFF0F151E),
    surfaceHigh = Color(0xFF16202D),
    surfaceHighest = Color(0xFF1D2938),
    teal = Color(0xFF5EEAD4),
    tealDeep = Color(0xFF0F766E),
    onTeal = Color(0xFF0A0E14),
    blue = Color(0xFF60A5FA),
    pink = Color(0xFFF472B6),
    amber = Color(0xFFFBBF24),
    red = Color(0xFFF87171),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    outlineSoft = Color(0xFF263244),
)

val LightAppColors = AppColors(
    isDark = false,
    background = Color(0xFFF6F8FB),
    surfaceLow = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEEF2F7),
    surfaceHighest = Color(0xFFE1E7EF),
    teal = Color(0xFF0F766E),
    tealDeep = Color(0xFF115E59),
    onTeal = Color(0xFFFFFFFF),
    blue = Color(0xFF2563EB),
    pink = Color(0xFFDB2777),
    amber = Color(0xFFB45309),
    red = Color(0xFFDC2626),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    outlineSoft = Color(0xFFCBD5E1),
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

/** Convenience accessor used by every screen: `AppTheme.colors.teal`, etc. */
object AppTheme {
    val colors: AppColors
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalAppColors.current
}
