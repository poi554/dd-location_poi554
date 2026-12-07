package com.duang777.phantomloc.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Material 3 没有的几个语义色：运行态薄荷、警示琥珀、浮层表面。 */
@Immutable
data class PhantomColors(
    val running: Color,
    val onRunning: Color,
    val runningContainer: Color,
    val onRunningContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val floating: Color,
    val hairline: Color,
)

private val LightPhantom = PhantomColors(
    running = Mint,
    onRunning = Color(0xFF04372B),
    runningContainer = Color(0xFFD8F7EE),
    onRunningContainer = Color(0xFF0A5C47),
    warning = Amber,
    warningContainer = Color(0xFFFFF1D6),
    onWarningContainer = Color(0xFF6B4300),
    floating = Color(0xFFFFFFFF),
    hairline = Color(0x14151833),
)

private val DarkPhantom = PhantomColors(
    running = Color(0xFF2FDDB1),
    onRunning = Color(0xFF03281F),
    runningContainer = Color(0xFF12382F),
    onRunningContainer = Color(0xFF9CF0D8),
    warning = Color(0xFFFFC15A),
    warningContainer = Color(0xFF3B2D12),
    onWarningContainer = Color(0xFFFFDFA6),
    floating = Color(0xFF1B1D36),
    hairline = Color(0x1FFFFFFF),
)

private val LightScheme = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E6FF),
    onPrimaryContainer = Color(0xFF16167A),
    secondary = Mint,
    onSecondary = Color(0xFF04372B),
    secondaryContainer = Color(0xFFD8F7EE),
    onSecondaryContainer = Color(0xFF0A5C47),
    tertiary = Amber,
    onTertiary = Color(0xFF3B2600),
    background = Color(0xFFF4F5FB),
    onBackground = Color(0xFF15172B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF15172B),
    surfaceVariant = Color(0xFFEEF0F9),
    onSurfaceVariant = Color(0xFF5A5F7A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FD),
    surfaceContainer = Color(0xFFF1F2FA),
    surfaceContainerHigh = Color(0xFFEBEDF8),
    surfaceContainerHighest = Color(0xFFE4E6F4),
    outline = Color(0xFF9CA1BA),
    outlineVariant = Color(0xFFDDE0EE),
    error = Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFFE3E4),
    onErrorContainer = Color(0xFF7A1418),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8C8CFF),
    onPrimary = Color(0xFF0C0C3D),
    primaryContainer = Color(0xFF2B2B8F),
    onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Color(0xFF2FDDB1),
    onSecondary = Color(0xFF03281F),
    secondaryContainer = Color(0xFF12382F),
    onSecondaryContainer = Color(0xFF9CF0D8),
    tertiary = Color(0xFFFFC15A),
    onTertiary = Color(0xFF3B2600),
    background = Color(0xFF0E0F1F),
    onBackground = Color(0xFFE9EAF7),
    surface = Color(0xFF16182C),
    onSurface = Color(0xFFE9EAF7),
    surfaceVariant = Color(0xFF23263F),
    onSurfaceVariant = Color(0xFFA9AEC9),
    surfaceContainerLowest = Color(0xFF0B0C19),
    surfaceContainerLow = Color(0xFF14162A),
    surfaceContainer = Color(0xFF1B1D36),
    surfaceContainerHigh = Color(0xFF23263F),
    surfaceContainerHighest = Color(0xFF2C3050),
    outline = Color(0xFF6E7391),
    outlineVariant = Color(0xFF2E3250),
    error = Color(0xFFFF7A7F),
    onError = Color(0xFF3F0306),
    errorContainer = Color(0xFF4A1519),
    onErrorContainer = Color(0xFFFFD9DA),
)

private val PhantomShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val PhantomTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium),
)

val LocalPhantomColors = staticCompositionLocalOf { LightPhantom }

val MaterialTheme.phantom: PhantomColors
    @Composable get() = LocalPhantomColors.current

/** 自定义配色，不用动态取色，保证品牌色在所有机型（包括没有 Monet 的华为）上一致。 */
@Composable
fun PhantomTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme: ColorScheme = if (darkTheme) DarkScheme else LightScheme
    CompositionLocalProvider(LocalPhantomColors provides if (darkTheme) DarkPhantom else LightPhantom) {
        MaterialTheme(colorScheme = scheme, shapes = PhantomShapes, typography = PhantomTypography, content = content)
    }
}
