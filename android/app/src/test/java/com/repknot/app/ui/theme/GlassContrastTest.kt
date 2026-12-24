package com.repknot.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text on the background at its brightest points, for the fixed scheme and four wallpaper colours. */
class GlassContrastTest {
    /** Android 12+ derives containers at tone 30 and primary at tone 80 of the wallpaper's hue. */
    private fun wallpaper(primary: Long, primaryContainer: Long, tertiaryContainer: Long) = darkColorScheme(
        primary = Color(primary), primaryContainer = Color(primaryContainer), tertiaryContainer = Color(tertiaryContainer))

    private val schemes = listOf(
        RepknotColors,
        wallpaper(0xFFADC6FF, 0xFF2B4678, 0xFF573E5C),  // blue
        wallpaper(0xFFB1D18A, 0xFF354E16, 0xFF1F4E4B),  // green
        wallpaper(0xFFD0BCFF, 0xFF4F378B, 0xFF633B48),  // violet
        wallpaper(0xFFFFB68E, 0xFF6F3811, 0xFF4B4720),  // orange
    )

    private class Case(val colors: ColorScheme) {
        val base = colors.surfaceContainerLowest
        // The sheen lies over the top glow, so their shared corner is the brightest spot; the glows never meet.
        val corners = listOf(
            SheenColor.compositeOver(colors.primaryContainer.copy(alpha = TopGlowAlpha).compositeOver(base)),
            colors.tertiaryContainer.copy(alpha = BottomGlowAlpha).compositeOver(base),
        )
        val clear = corners + corners.flatMap { listOf(GlassTint.compositeOver(it), BarTint.compositeOver(it)) }
        // The logger's next-set row.
        val nextRow = corners.map { colors.primary.copy(alpha = 0.10f).compositeOver(it) }
        val solid = listOf(colors.surfaceContainerLow, colors.surfaceContainer, colors.surfaceContainerHigh)

        fun contrast(text: Color, background: Color): Float {
            val a = text.compositeOver(background).luminance() + 0.05f
            val b = background.luminance() + 0.05f
            return maxOf(a, b) / minOf(a, b)
        }

        fun assertReadable(minimum: Float, texts: List<Color>, backgrounds: List<Color>) {
            for (text in texts) for (background in backgrounds) {
                val ratio = contrast(text, background)
                assertTrue("$text on $background is $ratio", ratio >= minimum)
            }
        }
    }

    private fun eachScheme(check: Case.() -> Unit) = schemes.forEach { Case(it.withSolidTint()).check() }

    @Test fun bodyTextIsReadableOnEverySurface() = eachScheme {
        assertReadable(4.5f, listOf(colors.onSurface, colors.onSurfaceVariant, colors.primary, colors.error, DeltaUp, DeltaDown),
            clear + nextRow + solid)
    }

    @Test fun finishedExercisesAreReadableInTheSolidList() = eachScheme {
        assertReadable(4.5f, listOf(colors.onSurfaceVariant.copy(alpha = 0.7f)), listOf(colors.surfaceContainerHigh))
    }

    @Test fun largeFaintDashIsReadable() = eachScheme {
        assertReadable(3f, listOf(colors.onSurfaceVariant.copy(alpha = 0.7f)), clear + nextRow)
    }

    @Test fun theButtonIsReadableFilledAndOvertime() = eachScheme {
        assertReadable(4.5f, listOf(colors.onPrimaryContainer),
            listOf(colors.primaryContainer) + corners.map { GlassTint.compositeOver(it) })
        assertReadable(4.5f, listOf(RestOvertime), listOf(RestOvertimeFill))
    }
}
