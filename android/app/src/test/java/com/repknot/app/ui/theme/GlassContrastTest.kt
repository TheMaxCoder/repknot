package com.repknot.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text on the background at its brightest points, for the fixed scheme (wallpaper schemes keep the same tones). */
class GlassContrastTest {
    private val colors = RepknotColors.withSolidTint()

    private val base = colors.surfaceContainerLowest
    // The sheen lies over the top glow, so their shared corner is the brightest spot; the glows never meet.
    private val corners = listOf(
        SheenColor.compositeOver(colors.primaryContainer.copy(alpha = TopGlowAlpha).compositeOver(base)),
        colors.tertiaryContainer.copy(alpha = BottomGlowAlpha).compositeOver(base),
    )
    private val clear = corners + corners.flatMap { listOf(GlassTint.compositeOver(it), BarTint.compositeOver(it)) }
    // The logger's next-set row.
    private val nextRow = corners.map { colors.primary.copy(alpha = 0.10f).compositeOver(it) }
    private val solid = listOf(colors.surfaceContainerLow, colors.surfaceContainer, colors.surfaceContainerHigh)

    private fun contrast(text: Color, background: Color): Float {
        val a = text.compositeOver(background).luminance() + 0.05f
        val b = background.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }

    private fun assertReadable(minimum: Float, texts: List<Color>, backgrounds: List<Color>) {
        for (text in texts) for (background in backgrounds) {
            val ratio = contrast(text, background)
            assertTrue("$text on $background is $ratio", ratio >= minimum)
        }
    }

    @Test fun bodyTextIsReadableOnEverySurface() {
        assertReadable(4.5f, listOf(colors.onSurface, colors.onSurfaceVariant, colors.primary, colors.error, DeltaUp, DeltaDown),
            clear + nextRow + solid)
    }

    @Test fun finishedExercisesAreReadableInTheSolidList() {
        assertReadable(4.5f, listOf(colors.onSurfaceVariant.copy(alpha = 0.7f)), listOf(colors.surfaceContainerHigh))
    }

    @Test fun largeFaintDashIsReadable() {
        assertReadable(3f, listOf(colors.onSurfaceVariant.copy(alpha = 0.7f)), clear + nextRow)
    }

    @Test fun theButtonIsReadableFilledAndOvertime() {
        assertReadable(4.5f, listOf(colors.onPrimaryContainer),
            listOf(colors.primaryContainer) + corners.map { GlassTint.compositeOver(it) })
        assertReadable(4.5f, listOf(RestOvertime), listOf(RestOvertimeFill))
    }
}
