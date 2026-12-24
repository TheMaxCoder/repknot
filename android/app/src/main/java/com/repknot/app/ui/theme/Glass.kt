package com.repknot.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

// The background and glass strengths, shared with the contrast test. Glows are the scheme's containers
// at these alphas over the base: lower than the approved sample's, whose containers were darker.
internal const val TopGlowAlpha = 0.42f
internal const val BottomGlowAlpha = 0.38f
private const val SolidTintAlpha = 0.2f
internal val SheenColor = Color(0x12FFFFFF)
internal val GlassTint = Color(0x14FFFFFF)
private val GlassEdge = Color(0x0FFFFFFF)
private val GlassTopEdge = Color(0x24FFFFFF)
internal val BarTint = Color(0x0AFFFFFF)
private val BarEdge = Color(0x14FFFFFF)

/** Sheets, menus, dialogs, the exercise list and dragged rows stay solid, lightly tinted. */
internal fun ColorScheme.withSolidTint(): ColorScheme {
    fun tint(color: Color) = primaryContainer.copy(alpha = SolidTintAlpha).compositeOver(color)
    return copy(surfaceContainerLow = tint(surfaceContainerLow), surfaceContainer = tint(surfaceContainer),
        surfaceContainerHigh = tint(surfaceContainerHigh))
}

/**
 * The app's one background: a near-black base, a glow from two corners and a faint sheen. It has its
 * own layer and reads only the color scheme, so nothing above it (the timer included) redraws it.
 */
@Composable
fun GlowRoot(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().graphicsLayer()
            .glow(colors.surfaceContainerLowest, colors.primaryContainer, colors.tertiaryContainer))
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}

private fun Modifier.glow(base: Color, top: Color, bottom: Color) = drawWithCache {
    val w = size.width
    val h = size.height
    // Each glow is an ellipse: a circle of the horizontal radius, scaled to the vertical one.
    val topRadius = w * 1.2f
    val topScale = h * 0.6f / topRadius
    val topBrush = Brush.radialGradient(0f to top.copy(alpha = TopGlowAlpha), 0.72f to top.copy(alpha = 0f),
        center = Offset.Zero, radius = topRadius)
    val corner = Offset(w, h)
    val bottomRadius = w * 1.1f
    val bottomScale = h * 0.55f / bottomRadius
    val bottomBrush = Brush.radialGradient(0f to bottom.copy(alpha = BottomGlowAlpha), 0.74f to bottom.copy(alpha = 0f),
        center = corner, radius = bottomRadius)
    // The sheen runs down to the right, 155 degrees as in the sample, and is gone 26% along.
    val along = Offset(0.4226f, 0.9063f)
    val length = along.x * w + along.y * h
    val start = Offset(w / 2f, h / 2f) - along * (length / 2f)
    val sheen = Brush.linearGradient(listOf(SheenColor, SheenColor.copy(alpha = 0f)),
        start = start, end = start + along * (length * 0.26f))
    onDrawBehind {
        drawRect(base)
        scale(1f, topScale, pivot = Offset.Zero) { drawRect(topBrush, size = Size(w, h / topScale)) }
        scale(1f, bottomScale, pivot = corner) {
            drawRect(bottomBrush, topLeft = Offset(0f, h - h / bottomScale), size = Size(w, h / bottomScale))
        }
        drawRect(sheen)
    }
}

/** A hairline edge, a little lighter along the top. */
@Composable
internal fun glassBorder(): BorderStroke {
    val fade = with(LocalDensity.current) { 24.dp.toPx() }
    return BorderStroke(1.dp, Brush.verticalGradient(listOf(GlassTopEdge, GlassEdge), endY = fade))
}

/** The one card style: tinted glass, without elevation (a shadow would show through). */
@Composable
internal fun GlassSurface(shape: Shape, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
                          content: @Composable () -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    if (onClick == null) Surface(modifier, shape, GlassTint, onSurface, border = glassBorder(), content = content)
    else Surface(onClick, modifier, shape = shape, color = GlassTint, contentColor = onSurface,
        border = glassBorder(), content = content)
}

/** The hairline along the top of a bottom bar. */
internal fun Modifier.barEdge() = drawWithContent {
    drawContent()
    drawRect(BarEdge, size = Size(size.width, 1.dp.toPx()))
}
