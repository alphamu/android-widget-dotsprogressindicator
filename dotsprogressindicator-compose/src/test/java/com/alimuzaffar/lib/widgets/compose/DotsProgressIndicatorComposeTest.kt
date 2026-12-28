package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alimuzaffar.lib.widgets.DotsProgressIndicator as DotsProgressIndicatorView
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TAG = "dots"

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class DotsProgressIndicatorComposeTest {
    private val motion = object : MotionDurationScale {
        override var scaleFactor by mutableFloatStateOf(1f)
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>(motion)

    private val tag = Modifier.testTag(TAG)

    @Before
    fun setUp() {
        rule.mainClock.autoAdvance = false
    }

    private fun setContent(
        constraints: Constraints = Constraints(maxWidth = 600),
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            Layout(content) { measurables, _ ->
                val placeables = measurables.map { it.measure(constraints) }
                layout(600, 600) { placeables.forEach { it.place(0, 0) } }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    /** Draws every frame, as Android does. The dots only move if they are drawn. */
    private fun advance(millis: Long) {
        Snapshot.sendApplyNotifications()
        repeat((millis / 16).toInt()) {
            rule.mainClock.advanceTimeByFrame()
            draw()
        }
    }

    private fun draw(): Bitmap = rule.runOnUiThread {
        val content = rule.activity.findViewById<View>(android.R.id.content)
        Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(android.graphics.Color.LTGRAY)
            content.draw(canvas)
        }
    }

    private fun bounds() = rule.onNodeWithTag(TAG).fetchSemanticsNode().boundsInRoot

    private fun size() = bounds().let { it.width.toInt() to it.height.toInt() }

    private fun picture(): Bitmap {
        val (width, height) = size()
        val offset = rule.onNodeWithTag(TAG).fetchSemanticsNode().positionInWindow
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val location = IntArray(2).also { content.getLocationInWindow(it) }
        return Bitmap.createBitmap(
            draw(), offset.x.toInt() - location[0], offset.y.toInt() - location[1], width, height,
        )
    }

    private fun exists() = rule.onAllNodesWithTag(TAG).fetchSemanticsNodes().isNotEmpty()

    private fun save(name: String, frames: List<Bitmap>) {
        val gap = 4
        val strip = Bitmap.createBitmap(
            frames.maxOf { it.width }, frames.sumOf { it.height + gap }, Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(strip)
        var y = 0f
        for (frame in frames) {
            canvas.drawBitmap(frame, 0f, y, null)
            y += frame.height + gap
        }
        File("build/frames").apply { mkdirs() }.resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `looks like the view`() {
        motion.scaleFactor = 0f
        setContent(Constraints.fixedWidth(300)) { DotsProgressIndicator(tag) }
        advance(32)
        val compose = picture()
        val view = rule.runOnUiThread {
            val view = DotsProgressIndicatorView(rule.activity)
            view.measure(
                MeasureSpec.makeMeasureSpec(300, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.drawColor(android.graphics.Color.LTGRAY)
                view.draw(canvas)
            }
        }
        save("view-compose", listOf(view, compose))
        assertEquals(view.width to view.height, compose.width to compose.height)
        val largest = (0 until view.width).maxOf { x ->
            (0 until view.height).maxOf { y ->
                val a = view.getPixel(x, y)
                val b = compose.getPixel(x, y)
                listOf(16, 8, 0).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
            }
        }
        // Not drawn with the same Paint, so rounded differently.
        assertTrue("$largest", largest <= 2)
    }

    @Test
    fun `bounces and repeats`() {
        setContent(Constraints.fixedWidth(300)) { DotsProgressIndicator(tag) }
        val frames = List(34) { if (it > 0) advance(48); picture() }
        save("bounce", frames)
        assertFalse(frames[1].sameAs(frames[4]))
    }

    @Test
    fun `is mirrored from right to left`() {
        setContent(Constraints.fixedWidth(300)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DotsProgressIndicator(tag)
            }
        }
        val frames = List(6) { if (it > 0) advance(80); picture() }
        save("rtl", frames)
        assertEquals(android.graphics.Color.RED, frames[0].getPixel(250, 140))
    }

    @Test
    fun `measures itself`() {
        var dotSize by mutableStateOf(Dp.Unspecified)
        var dotCount by mutableIntStateOf(3)
        setContent {
            DotsProgressIndicator(
                tag, dotCount = dotCount, dotSize = dotSize,
                colors = listOf(Color.Magenta, Color.Cyan),
            )
        }
        assertEquals(100 to 56, size())
        dotSize = 20.dp
        advance(32)
        assertEquals(136 to 80, size())
        dotCount = 5
        advance(112)
        assertEquals(232 to 80, size())
        save("set-size", listOf(picture()))
    }

    @Test
    fun `shows and hides after the delay, but not for quick changes`() {
        var isVisible by mutableStateOf(false)
        setContent { DotsProgressIndicator(tag, isVisible) }
        fun set(value: Boolean, millis: Long) {
            isVisible = value
            advance(millis)
        }
        assertFalse(exists())
        set(true, 900)
        assertFalse(exists())
        advance(200)
        assertTrue(exists())
        set(false, 400)
        set(true, 400)
        set(false, 400)
        set(true, 2_000)
        assertTrue(exists())
        set(false, 900)
        assertTrue(exists())
        advance(200)
        assertFalse(exists())
    }

    @Test
    fun `asks for no frames while it is not drawn`() {
        val state = DotsProgressState(3)
        var frames = 0
        rule.setContent {
            LaunchedEffect(Unit) { state.run() }
            LaunchedEffect(Unit) {
                snapshotFlow { state.bounce(0) }.collect { frames++ }
            }
        }
        // It may take a few frames to notice.
        rule.mainClock.advanceTimeBy(160)
        val framesUntilStop = frames
        assertTrue("$frames", frames <= 5)
        rule.mainClock.advanceTimeBy(1_600)
        assertEquals(framesUntilStop, frames)
        repeat(10) {
            state.onDrawn()
            rule.mainClock.advanceTimeBy(32)
        }
        assertTrue("$frames", frames - framesUntilStop > 8)
    }

    @Test
    fun `moves with every frame although some are drawn late`() {
        val state = DotsProgressState(3)
        var frames = 0
        rule.setContent {
            LaunchedEffect(Unit) { state.run() }
            LaunchedEffect(Unit) {
                snapshotFlow { state.bounce(0) }.collect { frames++ }
            }
        }
        repeat(20) {
            rule.mainClock.advanceTimeByFrame()
            if (it % 2 == 1) state.onDrawn()
        }
        assertTrue("$frames", frames > 15)
    }

    @Test
    fun `shows the dots still when animations are off`() {
        setContent { DotsProgressIndicator(tag) }
        val start = picture()
        advance(208)
        assertFalse(start.sameAs(picture()))
        motion.scaleFactor = 0f
        advance(48)
        assertTrue(start.sameAs(picture()))
        motion.scaleFactor = 1f
        advance(208)
        assertFalse(start.sameAs(picture()))
    }

    @Test
    fun `screen readers get an indeterminate progress bar`() {
        setContent { DotsProgressIndicator(tag) }
        val info = rule.onNodeWithTag(TAG).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(ProgressBarRangeInfo.Indeterminate, info)
    }
}
