package com.logosforgestudios.romodel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.ui.theme.ProStudioColorScheme
import com.logosforgestudios.romodel.ui.theme.StudioDarkColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ThemePresetTest {

    private fun contrastRatio(foreground: Color, background: Color): Float {
        val foregroundLuminance = foreground.luminance()
        val backgroundLuminance = background.luminance()
        val lighter = max(foregroundLuminance, backgroundLuminance)
        val darker = min(foregroundLuminance, backgroundLuminance)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun proStudioPresetRoundTripsByName() {
        assertEquals(
            ThemePreset.PRO_STUDIO,
            ThemePreset.valueOf(ThemePreset.PRO_STUDIO.name)
        )
        assertEquals(5, ThemePreset.entries.size)
    }

    @Test
    fun proStudioPaletteDiffersFromStudioDark() {
        assertNotEquals(StudioDarkColorScheme.primary, ProStudioColorScheme.primary)
        assertNotEquals(StudioDarkColorScheme.background, ProStudioColorScheme.background)
        assertNotEquals(StudioDarkColorScheme.secondary, ProStudioColorScheme.secondary)
    }

    @Test
    fun proStudioTextPairsMeetContrastMinimums() {
        val scheme = ProStudioColorScheme
        assertTrue(contrastRatio(scheme.onSurface, scheme.background) >= 4.5f)
        assertTrue(contrastRatio(scheme.onSurfaceVariant, scheme.background) >= 4.5f)
        assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5f)
        assertTrue(contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5f)
        assertTrue(contrastRatio(scheme.onSecondary, scheme.secondary) >= 4.5f)
        assertTrue(contrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5f)
        assertTrue(contrastRatio(scheme.onTertiary, scheme.tertiary) >= 4.5f)
        assertTrue(contrastRatio(scheme.onTertiaryContainer, scheme.tertiaryContainer) >= 4.5f)
        assertTrue(contrastRatio(scheme.primary, scheme.background) >= 4.5f)
        assertTrue(contrastRatio(scheme.outline, scheme.background) >= 3f)
    }
}
