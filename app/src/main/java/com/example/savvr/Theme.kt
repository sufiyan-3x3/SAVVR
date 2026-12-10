package com.example.savvr

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Savvr design tokens. Monochrome only, flat fills, hard edges (0-4dp radius).
 * Typefaces: Jost (headings) and DM Sans (body), bundled as local font resources
 * (res/font/jost.ttf, res/font/dm_sans.ttf) - no Google Play Services dependency.
 */

private val Jost = FontFamily(Font(R.font.jost))
private val DmSans = FontFamily(Font(R.font.dm_sans))

val SavvrTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = Jost, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = Jost, fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = Jost, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp
    ),
    bodyLarge = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 15.sp),
    // Eyebrow style: the only place uppercase is used. Apply with .uppercase() at the call site.
    labelSmall = TextStyle(
        fontFamily = DmSans, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.5.sp
    )
)

/** Dark is the hero theme and the default. */
private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF5F5F2),          // solid white primary button
    onPrimary = Color(0xFF0A0A0A),
    background = Color(0xFF0A0A0A),       // ink
    onBackground = Color(0xFFF5F5F2),     // text
    surface = Color(0xFF141414),
    onSurface = Color(0xFFF5F5F2),
    surfaceVariant = Color(0xFF1C1C1C),   // raised surface
    onSurfaceVariant = Color(0xFF8A8A8A), // muted text
    outline = Color(0xFF2A2A2A),          // line
    error = Color(0xFFC77A7A)
)

/** Light is a deliberate inverse, not an automatic color flip. */
private val LightScheme = lightColorScheme(
    primary = Color(0xFF0A0A0A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F5F2),       // paper
    onBackground = Color(0xFF0A0A0A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFFEFEFEC),
    onSurfaceVariant = Color(0xFF6B6B6B), // muted text
    outline = Color(0xFFDEDEDA),          // line
    error = Color(0xFFB54A4A)
)

private val SavvrShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

/** mode: 0 = follow system, 1 = light, 2 = dark. */
@Composable
fun SavvrTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = SavvrTypography,
        shapes = SavvrShapes,
        content = content
    )
}
