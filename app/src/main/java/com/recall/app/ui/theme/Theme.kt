package com.recall.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * RECALL design system — "editorial minimalism".
 * Warm paper neutrals, one ink-blue accent, a serif for headlines and a sans for everything
 * that is read quickly. Status colours are muted so nothing shouts except what is overdue.
 */

private val InkBlue = Color(0xFF2B4C7E)
private val InkBlueDark = Color(0xFFA9C1E8)

private val Light = lightColorScheme(
    primary = InkBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE5F2),
    onPrimaryContainer = Color(0xFF0E2446),
    secondary = Color(0xFF5A6170),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E8EC),
    onSecondaryContainer = Color(0xFF1D222C),
    tertiary = Color(0xFF3D6B4A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCEBDF),
    onTertiaryContainer = Color(0xFF0F2A17),
    error = Color(0xFFA4442E),
    onError = Color.White,
    errorContainer = Color(0xFFF5E1DA),
    onErrorContainer = Color(0xFF45150A),
    background = Color(0xFFF8F7F3),
    onBackground = Color(0xFF1B1B19),
    surface = Color(0xFFF8F7F3),
    onSurface = Color(0xFF1B1B19),
    surfaceVariant = Color(0xFFECEAE4),
    onSurfaceVariant = Color(0xFF5F5D58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F2ED),
    surfaceContainer = Color(0xFFEFEDE8),
    surfaceContainerHigh = Color(0xFFE9E7E1),
    surfaceContainerHighest = Color(0xFFE3E1DB),
    outline = Color(0xFFC9C6BE),
    outlineVariant = Color(0xFFE1DED7),
    inverseSurface = Color(0xFF30302D),
    inverseOnSurface = Color(0xFFF3F1EC),
)

private val Dark = darkColorScheme(
    primary = InkBlueDark,
    onPrimary = Color(0xFF0F2547),
    primaryContainer = Color(0xFF223B61),
    onPrimaryContainer = Color(0xFFDCE6F8),
    secondary = Color(0xFFBFC5D2),
    onSecondary = Color(0xFF29303C),
    secondaryContainer = Color(0xFF2E333C),
    onSecondaryContainer = Color(0xFFDDE1EA),
    tertiary = Color(0xFF9CCAA7),
    onTertiary = Color(0xFF0F2A17),
    tertiaryContainer = Color(0xFF234430),
    onTertiaryContainer = Color(0xFFCDE8D3),
    error = Color(0xFFE9A08E),
    onError = Color(0xFF45150A),
    errorContainer = Color(0xFF5A2618),
    onErrorContainer = Color(0xFFF8DDD5),
    background = Color(0xFF0B0B0C),
    onBackground = Color(0xFFE8E6E1),
    surface = Color(0xFF0B0B0C),
    onSurface = Color(0xFFE8E6E1),
    surfaceVariant = Color(0xFF2A2927),
    onSurfaceVariant = Color(0xFFB2AFA8),
    surfaceContainerLowest = Color(0xFF0E0E10),
    surfaceContainerLow = Color(0xFF131315),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF1E1E21),
    surfaceContainerHighest = Color(0xFF302F2D),
    outline = Color(0xFF4A4945),
    outlineVariant = Color(0xFF26262A),
    inverseSurface = Color(0xFFE8E6E1),
    inverseOnSurface = Color(0xFF30302D),
)

private val Serif = FontFamily.Serif
private val Sans = FontFamily.Default

private val RecallTypography = Typography(
    displaySmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 27.sp, lineHeight = 34.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 23.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.1.sp),
)

private val RecallShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/** Spacing scale — every gap in the app comes from here. */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val gutter = 20.dp
}

@Immutable
data class StatusColors(val overdue: Color, val due: Color, val done: Color, val partial: Color, val muted: Color)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified)
}

private fun statusFor(c: ColorScheme, dark: Boolean) = StatusColors(
    overdue = c.error,
    due = c.primary,
    done = c.tertiary,
    partial = if (dark) Color(0xFFE2C27A) else Color(0xFF9A6B12),
    muted = c.onSurfaceVariant,
)

@Composable
fun RecallTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme = if (darkTheme) Dark else Light
    androidx.compose.runtime.CompositionLocalProvider(
        LocalStatusColors provides statusFor(scheme, darkTheme),
        androidx.compose.material3.LocalContentColor provides scheme.onBackground,
    ) {
        MaterialTheme(colorScheme = scheme, typography = RecallTypography, shapes = RecallShapes, content = content)
    }
}
