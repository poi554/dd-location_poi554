package com.duang777.phantomloc.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duang777.phantomloc.R

/** Material 3 没有的语义色：Volt（模拟中）、Stop、描边，以及随主题翻转的 Ink / Paper。 */
@Immutable
data class PhantomColors(
    val ink: Color,
    val onInk: Color,
    val volt: Color,
    val onVolt: Color,
    val stop: Color,
    val onStop: Color,
    val line: Color,
    val secondaryText: Color,
    /** 深色舞台块：Volt 要配深底才看得清，所以不随主题翻成浅色。 */
    val stage: Color,
    val onStage: Color,
)

private val LightPhantom = PhantomColors(
    ink = InkLight,
    onInk = PaperLight,
    volt = Volt,
    onVolt = OnAccent,
    stop = StopLight,
    onStop = OnAccent,
    line = Color(0xFFE3E4DE),
    secondaryText = Color(0xFF5E625B),
    stage = InkLight,
    onStage = Color(0xFFF2F3EE),
)

private val DarkPhantom = PhantomColors(
    ink = InkDark,
    onInk = PaperDark,
    volt = Volt,
    onVolt = OnAccent,
    stop = StopDark,
    onStop = OnAccent,
    line = Color(0xFF2A2D33),
    secondaryText = Color(0xFF9A9E96),
    stage = Color(0xFF2A2D33),
    onStage = Color(0xFFF2F3EE),
)

private val LightScheme = lightColorScheme(
    primary = InkLight,
    onPrimary = PaperLight,
    primaryContainer = Color(0xFFE8E9E3),
    onPrimaryContainer = InkLight,
    secondary = InkLight,
    onSecondary = PaperLight,
    secondaryContainer = Color(0xFFE8E9E3),
    onSecondaryContainer = InkLight,
    tertiary = Volt,
    onTertiary = OnAccent,
    tertiaryContainer = Volt,
    onTertiaryContainer = OnAccent,
    background = Color(0xFFF5F5F2),
    onBackground = InkLight,
    surface = PaperLight,
    onSurface = InkLight,
    surfaceVariant = Color(0xFFEFF0EB),
    onSurfaceVariant = Color(0xFF5E625B),
    surfaceTint = Color.Transparent,
    inverseSurface = InkLight,
    inverseOnSurface = Color(0xFFF2F3EE),
    inversePrimary = Volt,
    surfaceContainerLowest = PaperLight,
    surfaceContainerLow = Color(0xFFF8F8F5),
    surfaceContainer = Color(0xFFEFF0EB),
    surfaceContainerHigh = Color(0xFFE8E9E3),
    surfaceContainerHighest = Color(0xFFE1E2DC),
    outline = Color(0xFF8A8E86),
    outlineVariant = Color(0xFFE3E4DE),
    error = StopLight,
    onError = OnAccent,
    errorContainer = Color(0xFFFFE3DC),
    onErrorContainer = Color(0xFF5C1B0C),
)

private val DarkScheme = darkColorScheme(
    primary = InkDark,
    onPrimary = PaperDark,
    primaryContainer = Color(0xFF23262D),
    onPrimaryContainer = InkDark,
    secondary = InkDark,
    onSecondary = PaperDark,
    secondaryContainer = Color(0xFF23262D),
    onSecondaryContainer = InkDark,
    tertiary = Volt,
    onTertiary = OnAccent,
    tertiaryContainer = Volt,
    onTertiaryContainer = OnAccent,
    background = Color(0xFF0B0C0F),
    onBackground = InkDark,
    surface = PaperDark,
    onSurface = InkDark,
    surfaceVariant = Color(0xFF1C1F25),
    onSurfaceVariant = Color(0xFF9A9E96),
    surfaceTint = Color.Transparent,
    inverseSurface = InkDark,
    inverseOnSurface = OnAccent,
    inversePrimary = OnAccent,
    surfaceContainerLowest = Color(0xFF0B0C0F),
    surfaceContainerLow = Color(0xFF181A20),
    surfaceContainer = Color(0xFF1C1F25),
    surfaceContainerHigh = Color(0xFF23262D),
    surfaceContainerHighest = Color(0xFF2A2D33),
    outline = Color(0xFF6B6F68),
    outlineVariant = Color(0xFF2A2D33),
    error = StopDark,
    onError = OnAccent,
    errorContainer = Color(0xFF3A1D15),
    onErrorContainer = Color(0xFFFFD9CF),
)

/** 外层大卡片 32dp，内部分组 20dp，按钮全圆角（由各组件自己取 CircleShape / 全圆角）。 */
private val PhantomShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** 数字和拉丁字母用 Space Grotesk（OFL，可变字重，打包在 res/font），中文回落到系统字体。 */
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

/** 计时 44sp，坐标 20sp，都开等宽数字。 */
object NumberStyles {
    val Timer = TextStyle(
        fontFamily = SpaceGrotesk, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Medium,
        letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum",
    )
    val Coordinate = TextStyle(
        fontFamily = SpaceGrotesk, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum",
    )
    val Value = TextStyle(
        fontFamily = SpaceGrotesk, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum",
    )
    val Small = TextStyle(
        fontFamily = SpaceGrotesk, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum",
    )
}

/** 字号阶梯：标题 22sp/SemiBold，正文 15sp，辅助 13sp。 */
private val PhantomTypography = Typography(
    headlineMedium = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

val LocalPhantomColors = staticCompositionLocalOf { LightPhantom }

val MaterialTheme.phantom: PhantomColors
    @Composable get() = LocalPhantomColors.current

/** 自定义配色，不用动态取色，保证在没有 Monet 的华为上也一致。动效用 expressive 弹簧。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PhantomTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme: ColorScheme = if (darkTheme) DarkScheme else LightScheme
    CompositionLocalProvider(LocalPhantomColors provides if (darkTheme) DarkPhantom else LightPhantom) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = PhantomShapes,
            typography = PhantomTypography,
            content = content,
        )
    }
}
