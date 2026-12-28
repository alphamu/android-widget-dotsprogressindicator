package com.alimuzaffar.lib.widgets.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.delay

private val DefaultColors = listOf(Color.Red, Color.Blue, Color.Green)

/**
 * An indeterminate progress indicator that shows bouncing dots.
 *
 * @param isVisible whether to show the dots. A change only takes effect after
 * [visibilityChangeDelay], unless it is changed back before that, so that the dots do not flicker
 * when the work they stand for takes only a moment. Hidden dots take up no space.
 * @param visibilityChangeDelay how long to wait when [isVisible] changes, in milliseconds. The
 * first value takes effect at once.
 * @param dotCount the number of dots
 * @param dotSize the diameter of a dot. If not specified, the dots are as large as fits in the
 * width, which is 50 dp unless the [modifier] sets another.
 * @param spacing the space between two dots
 * @param colors the colors of the dots, repeated if there are more dots
 */
@Composable
public fun DotsProgressIndicator(
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    visibilityChangeDelay: Long = 1000,
    dotCount: Int = 3,
    dotSize: Dp = Dp.Unspecified,
    spacing: Dp = 4.dp,
    colors: List<Color> = DefaultColors,
) {
    require(dotCount > 0) { "dotCount must be positive" }
    require(colors.isNotEmpty()) { "colors must not be empty" }
    var isShown by remember { mutableStateOf(isVisible) }
    LaunchedEffect(isVisible) {
        if (isShown != isVisible) {
            delay(visibilityChangeDelay)
            isShown = isVisible
        }
    }
    if (isShown) BouncingDots(modifier, dotCount, dotSize, spacing, colors)
}

@Composable
private fun BouncingDots(
    modifier: Modifier,
    dotCount: Int,
    dotSize: Dp,
    spacing: Dp,
    colors: List<Color>,
) {
    val state = remember(dotCount) { DotsProgressState(dotCount) }
    LaunchedEffect(state) { state.run() }

    // All in pixels. A dot jumps as high as it is large.
    fun diameter(width: Float, height: Float, fixedSize: Float, space: Float) =
        if (dotSize.isSpecified) fixedSize
        else min((width - space * (dotCount - 1)) / dotCount, height / 2).coerceAtLeast(0f)

    Layout(
        modifier
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            // A layer of its own, so that nothing else is drawn again with every frame.
            .graphicsLayer()
            .drawBehind {
                val space = spacing.toPx()
                val diameter = diameter(size.width, size.height, dotSize.toPx(), space)
                val radius = diameter / 2
                val totalWidth = diameter * dotCount + space * (dotCount - 1)
                val left = (size.width - totalWidth) / 2 + radius
                val bottom = size.height / 2 + radius
                val isRtl = layoutDirection == LayoutDirection.Rtl
                for (dot in 0 until dotCount) {
                    val position = if (isRtl) dotCount - 1 - dot else dot
                    val x = left + position * (diameter + space)
                    val y = bottom - state.bounce(dot) * diameter
                    drawCircle(colors[dot % colors.size], radius, Offset(x, y))
                }
                state.onDrawn()
            },
    ) { _, constraints ->
        val space = spacing.toPx()
        val natural =
            if (dotSize.isSpecified) dotSize.toPx() * dotCount + space * (dotCount - 1)
            else 50.dp.toPx()
        val width = constraints.constrainWidth(ceil(natural).toInt())
        val diameter =
            diameter(width.toFloat(), Float.POSITIVE_INFINITY, dotSize.toPx(), space)
        layout(width, constraints.constrainHeight(ceil(2 * diameter).toInt())) {}
    }
}
