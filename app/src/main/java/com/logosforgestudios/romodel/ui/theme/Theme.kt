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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch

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

val ProStudioColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF6FA8DC),
    onPrimary = Color(0xFF0E2438),
    primaryContainer = Color(0xFF2F4A6B),
    onPrimaryContainer = Color(0xFFD6E8FA),
    secondary = Color(0xFFF2994A),
    onSecondary = Color(0xFF381D00),
    secondaryContainer = Color(0xFF59320E),
    onSecondaryContainer = Color(0xFFFFE0C2),
    tertiary = Color(0xFF7ED491),
    onTertiary = Color(0xFF0A2E14),
    tertiaryContainer = Color(0xFF1E4628),
    onTertiaryContainer = Color(0xFFD3F2DC),
    background = Color(0xFF232323),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF232323),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF383838),
    onSurfaceVariant = Color(0xFFB8B8B8),
    surfaceTint = Color(0xFF6FA8DC),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF232323),
    inversePrimary = Color(0xFF2F6DB3),
    error = StudioError,
    onError = StudioOnError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioOnErrorContainer,
    outline = Color(0xFF6E6E6E),
    outlineVariant = Color(0xFF3F3F3F),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF404040),
    surfaceDim = Color(0xFF1C1C1C),
    surfaceContainerLowest = Color(0xFF1A1A1A),
    surfaceContainerLow = Color(0xFF262626),
    surfaceContainer = Color(0xFF2D2D2D),
    surfaceContainerHigh = Color(0xFF363636),
    surfaceContainerHighest = Color(0xFF404040)
)

private val ProStudioShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

private val DesktopColorScheme: ColorScheme = StudioDarkColorScheme.copy(
    primary = Color(0xFF5B9BE6),
    onPrimary = Color(0xFF0B1B2E),
    primaryContainer = Color(0xFF3D5F8A),
    onPrimaryContainer = Color.White,
    background = Color(0xFF0E0E0E),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF161616),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF222222),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF161616),
    surfaceContainerHigh = Color(0xFF1D1D1D),
    surfaceContainerHighest = Color(0xFF282828),
    outline = Color(0xFF444444),
    outlineVariant = Color(0xFF2E2E2E)
)

private val DesktopShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp)
)


val LocalThemePreset = compositionLocalOf { ThemePreset.STUDIO_DARK }

@Composable
fun isPcMotion(): Boolean = LocalThemePreset.current == ThemePreset.PRO_STUDIO

private class PcIndicationNode(
    private val interactionSource: InteractionSource
) : Modifier.Node(), DrawModifierNode {
    private val alpha = Animatable(0f)
    private var pressed = false
    private var hovered = false
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release -> pressed = false
                    is PressInteraction.Cancel -> pressed = false
                    is HoverInteraction.Enter -> hovered = true
                    is HoverInteraction.Exit -> hovered = false
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
                val target = when {
                    pressed -> 0.16f
                    focused -> 0.10f
                    hovered -> 0.07f
                    else -> 0f
                }
                launch {
                    alpha.animateTo(target, animationSpec = tween(60))
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (alpha.value > 0f) {
            drawRect(
                color = Color.White.copy(alpha = alpha.value),
                size = size
            )
        }
    }
}

private object PcIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PcIndicationNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

@OptIn(ExperimentalMaterial3Api::class)
private val PcRippleConfiguration = RippleConfiguration(
    color = Color.White,
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.10f,
        focusedAlpha = 0.08f,
        hoveredAlpha = 0.05f,
        pressedAlpha = 0.12f
    )
)

@OptIn(ExperimentalMaterial3Api::class)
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
        ThemePreset.PRO_STUDIO -> ProStudioColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RoModelTypography,
        shapes = when (preset) {
            ThemePreset.DESKTOP -> DesktopShapes
            ThemePreset.PRO_STUDIO -> ProStudioShapes
            else -> RoModelShapes
        }
    ) {
        val density = LocalDensity.current
        val scale = when (preset) {
            ThemePreset.PRO_STUDIO -> 0.85f
            ThemePreset.DESKTOP -> 0.88f
            else -> 1f
        }
        val defaultIndication = LocalIndication.current
        val defaultRippleConfiguration = LocalRippleConfiguration.current
        val pcStyle = preset == ThemePreset.PRO_STUDIO
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * scale, density.fontScale),
            LocalThemePreset provides preset,
            LocalIndication provides if (pcStyle) PcIndication else defaultIndication,
            LocalRippleConfiguration provides if (pcStyle) {
                PcRippleConfiguration
            } else {
                defaultRippleConfiguration
            },
            content = content
        )
    }
}
