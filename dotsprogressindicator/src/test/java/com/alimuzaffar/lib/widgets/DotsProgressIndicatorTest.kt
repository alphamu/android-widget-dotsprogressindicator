package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.dotsprogressindicator.R
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

private const val FRAME = 16L
private const val WRAP = LayoutParams.WRAP_CONTENT

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("DEPRECATION") // buildAttributeSet, which has no simple replacement.
@Config(sdk = [28, 35], qualifiers = "xhdpi")
class DotsProgressIndicatorTest {
    private class CountingView(context: Context, attrs: AttributeSet?) :
        DotsProgressIndicator(context, attrs) {
        var invalidations = 0
        var layouts = 0
        var events = 0

        override fun invalidate() {
            super.invalidate()
            invalidations++
        }

        override fun requestLayout() {
            super.requestLayout()
            layouts++
        }

        override fun sendAccessibilityEventUnchecked(event: AccessibilityEvent) {
            events++
            super.sendAccessibilityEventUnchecked(event)
        }
    }

    private lateinit var controller: ActivityController<Activity>
    private lateinit var parent: FrameLayout

    @Before
    fun setUp() {
        // Otherwise idle() runs the frames of the endless animation forever.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME))
        controller = Robolectric.buildActivity(Activity::class.java).setup()
        parent = FrameLayout(controller.get())
        controller.get().setContentView(parent)
        advance(FRAME)
    }

    private fun advance(millis: Long) {
        var left = millis
        while (left > 0) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(minOf(left, FRAME)))
            left -= FRAME
        }
    }

    private fun create(vararg attributes: Pair<Int, String>): CountingView {
        val attrs = Robolectric.buildAttributeSet()
        attributes.forEach { (id, value) -> attrs.addAttribute(id, value) }
        return CountingView(controller.get(), attrs.build())
    }

    private fun shown(
        vararg attributes: Pair<Int, String>,
        width: Int = WRAP,
        height: Int = WRAP,
    ) = create(*attributes).also {
        parent.addView(it, LayoutParams(width, height))
        advance(FRAME)
    }

    private fun frame(view: View): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.drawColor(Color.LTGRAY)
            view.draw(canvas)
        }

    /** Saves the frames below each other. */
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

    /** The left, top, right and bottom of the pixels that are nearly this color. */
    private fun Bitmap.bounds(color: Int): List<Int> {
        val pixels = (0 until width).flatMap { x -> (0 until height).map { x to it } }
            .filter { (x, y) -> getPixel(x, y) == color }
        return listOf(
            pixels.minOf { it.first }, pixels.minOf { it.second },
            pixels.maxOf { it.first } + 1, pixels.maxOf { it.second } + 1,
        )
    }

    /** The outermost pixels of a circle are blended with the background. */
    private fun assertNear(expected: Int, actual: Int) =
        assertEquals(expected.toFloat(), actual.toFloat(), 2f)

    private fun CountingView.framesIn(millis: Long): Int {
        invalidations = 0
        advance(millis)
        return invalidations
    }

    private fun assertRuns(view: CountingView) {
        val frames = view.framesIn(320)
        assertTrue("$frames", frames in 18..22)
    }

    private fun turnAnimationsOff() {
        Settings.Global.putFloat(
            controller.get().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f,
        )
    }

    // region Looks

    @Test
    fun `each dot bounces twice, one after the other`() {
        val view = shown(width = 300)
        val frames = List(34) { if (it > 0) advance(48); frame(view) }
        save("bounce", frames)
        fun tops(color: Int) = frames.map { it.bounds(color)[1] }
        for (color in listOf(Color.RED, Color.BLUE, Color.GREEN)) {
            val tops = tops(color)
            assertTrue("$tops", tops.min() < 15)
            assertTrue("$tops", tops.max() > 90)
            val highest = (1 until tops.size - 1)
                .count { tops[it] < 40 && tops[it] < tops[it - 1] && tops[it] <= tops[it + 1] }
            assertEquals("$tops", 2, highest)
        }
        val start = { color: Int -> tops(color).indexOfFirst { it < 80 } }
        assertTrue(start(Color.RED) < start(Color.BLUE))
        assertTrue(start(Color.BLUE) < start(Color.GREEN))
    }

    @Test
    fun `best fit fills the width`() {
        turnAnimationsOff()
        val frame = frame(shown(R.attr.dotsSpacing to "10dp", width = 400))
        // (400 - 2 * 20) / 3 = 120
        save("best-fit", listOf(frame))
        assertEquals(400 to 240, frame.width to frame.height)
        assertNear(0, frame.bounds(Color.RED)[0])
        assertNear(400, frame.bounds(Color.GREEN)[2])
        assertNear(240, frame.bounds(Color.RED)[3])
        assertTrue(frame.bounds(Color.BLUE).let { it[2] - it[0] } in 116..120)
    }

    @Test
    fun `set size uses the diameter and the spacing`() {
        turnAnimationsOff()
        val frame = frame(
            shown(
                R.attr.dotsMode to "setSize",
                R.attr.dotsDiameter to "20dp",
                R.attr.dotsSpacing to "2dp",
            ),
        )
        save("set-size", listOf(frame))
        assertEquals(3 * 40 + 2 * 4 to 80, frame.width to frame.height)
        assertNear(44, frame.bounds(Color.BLUE)[0])
        assertNear(84, frame.bounds(Color.BLUE)[2])
    }

    @Test
    fun `repeats colors if there are more dots`() {
        turnAnimationsOff()
        val frame = frame(
            shown(
                R.attr.dotsMode to "setSize",
                R.attr.dotsDiameter to "20dp",
                R.attr.dotsSpacing to "0dp",
                R.attr.numberOfDots to "8",
            ),
        )
        save("repeat", listOf(frame))
        val default = listOf(Color.RED, Color.BLUE, Color.GREEN)
        assertEquals(List(8) { default[it % 3] }, List(8) { frame.getPixel(40 * it + 20, 60) })
    }

    @Test
    fun `keeps to its padding and centers in any shape`() {
        turnAnimationsOff()
        val view = create()
        view.setPadding(100, 20, 20, 60)
        parent.addView(view, LayoutParams(600, 300))
        advance(FRAME)
        val frame = frame(view)
        save("padding", listOf(frame))
        // 220 high inside the padding, so the dots are 110 and 346 wide in all.
        val left = 100 + (480 - 346) / 2
        assertNear(left, frame.bounds(Color.RED)[0])
        assertNear(left + 346, frame.bounds(Color.GREEN)[2])
        assertNear(240, frame.bounds(Color.RED)[3])
    }

    @Test
    fun `is mirrored from right to left`() {
        val application = controller.get().applicationInfo
        application.flags = application.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        val view = create()
        view.layoutDirection = View.LAYOUT_DIRECTION_RTL
        parent.addView(view, LayoutParams(300, WRAP))
        advance(FRAME)
        val frames = List(6) { if (it > 0) advance(80); frame(view) }
        save("rtl", frames)
        val frame = frames[0]
        assertTrue(frame.bounds(Color.RED)[0] > frame.bounds(Color.BLUE)[0])
        assertTrue(frame.bounds(Color.BLUE)[0] > frame.bounds(Color.GREEN)[0])
        assertTrue(frames[2].bounds(Color.RED)[1] < frames[2].bounds(Color.GREEN)[1])
    }

    @Test
    fun `measures itself`() {
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        fun atMost(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.AT_MOST)
        fun View.size(width: Int, height: Int): Pair<Int, Int> {
            measure(width, height)
            return measuredWidth to measuredHeight
        }

        val bestFit = create()
        // Dots of (100 - 16) / 3 = 28.
        assertEquals(100 to 56, bestFit.size(any, any))
        assertEquals(100 to 56, bestFit.size(atMost(1000), atMost(1000)))
        assertEquals(61 to 30, bestFit.size(atMost(61), any))
        assertEquals(316 to 200, bestFit.size(exactly(316), any))
        assertEquals(316 to 90, bestFit.size(exactly(316), exactly(90)))
        // Too narrow for the spacing.
        assertEquals(10 to 0, bestFit.size(exactly(10), any))
        bestFit.setPadding(10, 5, 20, 7)
        assertEquals(130 to 68, bestFit.size(any, any))

        val setSize = create(R.attr.dotsMode to "setSize", R.attr.dotsDiameter to "20dp")
        assertEquals(136 to 80, setSize.size(any, any))
        assertEquals(500 to 80, setSize.size(exactly(500), any))
        setSize.setPadding(10, 5, 20, 7)
        assertEquals(166 to 92, setSize.size(any, any))
    }

    // endregion

    // region Animation

    @Test
    fun `only redraws, once per frame`() {
        val view = shown(R.attr.numberOfDots to "6")
        view.layouts = 0
        assertRuns(view)
        assertEquals(0, view.layouts)
    }

    @Test
    fun `does nothing while not visible and resumes by itself`() {
        val view = shown(R.attr.visibilityChangeDelay to "0")
        assertRuns(view)

        view.visibility = View.INVISIBLE
        advance(FRAME)
        assertEquals(0, view.framesIn(1_000))
        view.visibility = View.VISIBLE
        assertRuns(view)

        parent.visibility = View.GONE
        advance(FRAME)
        assertEquals(0, view.framesIn(1_000))
        parent.visibility = View.VISIBLE
        assertRuns(view)

        // What Android does to the window when the activity stops and starts.
        controller.get().window.decorView.visibility = View.INVISIBLE
        advance(FRAME)
        assertEquals(0, view.framesIn(1_000))
        controller.get().window.decorView.visibility = View.VISIBLE
        advance(FRAME)
        assertRuns(view)

        parent.removeView(view)
        assertEquals(0, view.framesIn(1_000))
        parent.addView(view)
        advance(FRAME)
        assertRuns(view)
    }

    @Test
    fun `shows the dots still when animations are off`() {
        val view = shown()
        advance(200)
        turnAnimationsOff()
        parent.visibility = View.GONE
        parent.visibility = View.VISIBLE
        advance(FRAME)
        assertEquals(0, view.framesIn(1_000))
        val frame = frame(view)
        save("still", listOf(frame))
        for (color in listOf(Color.RED, Color.BLUE, Color.GREEN)) {
            assertNear(56, frame.bounds(color)[3])
        }
    }

    // endregion

    // region Delayed visibility

    @Test
    fun `shows and hides after the delay`() {
        val view = shown()
        view.visibility = View.GONE
        advance(900)
        assertEquals(View.VISIBLE, view.visibility)
        advance(200)
        assertEquals(View.GONE, view.visibility)
        view.visibility = View.VISIBLE
        advance(900)
        assertEquals(View.GONE, view.visibility)
        advance(200)
        assertEquals(View.VISIBLE, view.visibility)
        assertRuns(view)
    }

    @Test
    fun `ends as last asked after quick changes`() {
        val view = shown(R.attr.visibilityChangeDelay to "300")
        fun set(vararg visibilities: Int) = visibilities.forEach {
            view.visibility = it
            advance(100)
            assertEquals(View.VISIBLE, view.visibility)
        }
        set(View.GONE, View.VISIBLE, View.GONE, View.VISIBLE)
        advance(1_000)
        assertEquals(View.VISIBLE, view.visibility)

        set(View.GONE, View.VISIBLE, View.INVISIBLE)
        advance(1_000)
        assertEquals(View.INVISIBLE, view.visibility)
    }

    @Test
    fun `asking again does not start the delay again`() {
        val view = shown(R.attr.visibilityChangeDelay to "300")
        repeat(4) {
            view.visibility = View.GONE
            advance(100)
        }
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun `a pending change is made when detached and leaves nothing behind`() {
        val view = shown()
        view.visibility = View.GONE
        parent.removeView(view)
        assertEquals(View.GONE, view.visibility)

        parent.addView(view)
        view.visibility = View.VISIBLE
        parent.removeView(view)
        assertEquals(View.VISIBLE, view.visibility)
        assertEquals(0, view.framesIn(2_000))
        assertTrue(shadowOf(Looper.getMainLooper()).isIdle)
    }

    @Test
    fun `before it is attached it hides at once and shows with the delay`() {
        val view = create()
        view.visibility = View.GONE
        assertEquals(View.GONE, view.visibility)
        view.visibility = View.VISIBLE
        advance(2_000)
        assertEquals(View.GONE, view.visibility)
        parent.addView(view)
        advance(900)
        assertEquals(View.GONE, view.visibility)
        advance(200)
        assertEquals(View.VISIBLE, view.visibility)
        assertRuns(view)
    }

    // endregion

    @Test
    fun `screen readers get a progress bar without announcements`() {
        val manager = controller.get()
            .getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        shadowOf(manager).setEnabled(true)
        val view = shown()
        assertTrue(view.isImportantForAccessibility)
        val info = view.createAccessibilityNodeInfo()
        assertEquals("android.widget.ProgressBar", info.className)
        assertEquals(null, info.rangeInfo)
        view.events = 0
        advance(2_000)
        assertEquals(0, view.events)
        assertFalse(view.isFocusable)
    }
}
