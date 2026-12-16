package com.logosforgestudios.romodel.ui.theme

import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.logosforgestudios.romodel.engine.scene.ThemePreset

private val StudioBluePrimary = Color(0xFF528BFF)
private val StudioBlueOnPrimary = Color(0xFF0A1930)
private val StudioBlueContainer = Color(0xFF233B66)
private val StudioBlueOnContainer = Color(0xFFD6E4FF)

private val StudioOrangeSecondary = Color(0xFFFF9640)
private val StudioOrangeOnSecondary = Color(0xFF2E1500)
private val StudioOrangeContainer = Color(0xFF522B08)
private val StudioOrangeOnContainer = Color(0xFFFFDCC2)

private val StudioTealTertiary = Color(0xFF58C7A6)
private val StudioTealOnTertiary = Color(0xFF002E22)
private val StudioTealContainer = Color(0xFF164A3B)
private val StudioTealOnContainer = Color(0xFFC2F3E3)

private val StudioError = Color(0xFFFFB4AB)
private val StudioOnError = Color(0xFF690005)
private val StudioErrorContainer = Color(0xFF93000A)
private val StudioOnErrorContainer = Color(0xFFFFDAD6)

val StudioDarkColorScheme: ColorScheme = darkColorScheme(
    primary = StudioBluePrimary,
    onPrimary = StudioBlueOnPrimary,
    primaryContainer = StudioBlueContainer,
    onPrimaryContainer = StudioBlueOnContainer,
    secondary = StudioOrangeSecondary,
    onSecondary = StudioOrangeOnSecondary,
    secondaryContainer = StudioOrangeContainer,
    onSecondaryContainer = StudioOrangeOnContainer,
    tertiary = StudioTealTertiary,
    onTertiary = StudioTealOnTertiary,
    tertiaryContainer = StudioTealContainer,
    onTertiaryContainer = StudioTealOnContainer,
    background = Color(0xFF1D1F23),
    onBackground = Color(0xFFE6E8EC),
    surface = Color(0xFF1D1F23),
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF2C3037),
    onSurfaceVariant = Color(0xFFB3B9C4),
    surfaceTint = StudioBluePrimary,
    inverseSurface = Color(0xFFE6E8EC),
    inverseOnSurface = Color(0xFF1D1F23),
    inversePrimary = Color(0xFF2D5BB8),
    error = StudioError,
    onError = StudioOnError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioOnErrorContainer,
    outline = Color(0xFF525864),
    outlineVariant = Color(0xFF343841),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF353942),
    surfaceDim = Color(0xFF181A1E),
    surfaceContainerLowest = Color(0xFF282A2E),
    surfaceContainerLow = Color(0xFF22252A),
    surfaceContainer = Color(0xFF282B31),
    surfaceContainerHigh = Color(0xFF30343B),
    surfaceContainerHighest = Color(0xFF393E47)
)

val AmoledDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF689BFF),
    onPrimary = Color(0xFF081428),
    primaryContainer = Color(0xFF1E335A),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFFFA254),
    onSecondary = Color(0xFF291200),
    secondaryContainer = Color(0xFF472406),
    onSecondaryContainer = Color(0xFFFFE1C9),
    tertiary = Color(0xFF6AD4B4),
    onTertiary = Color(0xFF002B1F),
    tertiaryContainer = Color(0xFF124234),
    onTertiaryContainer = Color(0xFFC9F7E8),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF0F2F7),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF0F2F7),
    surfaceVariant = Color(0xFF161920),
    onSurfaceVariant = Color(0xFFB2BAC8),
    surfaceTint = Color(0xFF689BFF),
    inverseSurface = Color(0xFFF0F2F7),
    inverseOnSurface = Color(0xFF0A0B0E),
    inversePrimary = Color(0xFF2D5BB8),
    error = StudioError,
    onError = StudioOnError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioOnErrorContainer,
    outline = Color(0xFF3A4150),
    outlineVariant = Color(0xFF1F242E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF1F242F),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF0E1014),
    surfaceContainerLow = Color(0xFF080A0D),
    surfaceContainer = Color(0xFF101319),
    surfaceContainerHigh = Color(0xFF171B24),
    surfaceContainerHighest = Color(0xFF1F2430)
)

val RoModelTypography: Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp
    )
)

val RoModelShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val DesktopColorScheme: ColorScheme = StudioDarkColorScheme.copy(
    primary = Color(0xFF5B9BE6),
    onPrimary = Color(0xFF0B1B2E),
    primaryContainer = Color(0xFF3D5F8A),
    onPrimaryContainer = Color.White,
    background = Color(0xFF1D1D1D),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF2B2B2B),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF383838),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainerLowest = Color(0xFF1D1D1D),
    surfaceContainerLow = Color(0xFF252525),
    surfaceContainer = Color(0xFF2B2B2B),
    surfaceContainerHigh = Color(0xFF333333),
    surfaceContainerHighest = Color(0xFF3D3D3D),
    outline = Color(0xFF5A5A5A),
    outlineVariant = Color(0xFF454545)
)

private val DesktopShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp)
)

@Composable
fun RoModelTheme(
    preset: ThemePreset = ThemePreset.STUDIO_DARK,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when (preset) {
        ThemePreset.DYNAMIC_MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context)
            } else {
                StudioDarkColorScheme
            }
        }
        ThemePreset.STUDIO_DARK -> StudioDarkColorScheme
        ThemePreset.AMOLED_DARK -> AmoledDarkColorScheme
        ThemePreset.DESKTOP -> DesktopColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RoModelTypography,
        shapes = if (preset == ThemePreset.DESKTOP) DesktopShapes else RoModelShapes
    ) {
        // Desktop style packs the UI tighter, like a PC modelling tool.
        val density = LocalDensity.current
        val scale = if (preset == ThemePreset.DESKTOP) 0.88f else 1f
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * scale, density.fontScale),
            content = content
        )
    }
}
