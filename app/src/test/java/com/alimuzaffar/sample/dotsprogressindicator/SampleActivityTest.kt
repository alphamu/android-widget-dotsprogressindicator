package com.alimuzaffar.sample.dotsprogressindicator

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.alimuzaffar.lib.widgets.DotsProgressIndicator
import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

/** Without the test rule of Compose, which stops endless animations. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w360dp-h640dp-xhdpi")
class SampleActivityTest {
    private lateinit var root: View

    /** Draws every frame, as Android does. */
    private fun advance(millis: Int) = repeat(millis / 16) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        picture(root)
    }

    private fun picture(view: View): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            .also { view.draw(Canvas(it)) }

    private fun save(name: String) {
        File("build/frames").apply { mkdirs() }
            .resolve("$name-${Build.VERSION.SDK_INT}.png")
            .outputStream().use { picture(root).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tapButton() {
        val start = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 100f, 175f, 0)
            root.dispatchTouchEvent(event)
            event.recycle()
            advance(32)
        }
    }

    /** The delay of the Compose version follows the real clock, not that of Robolectric. */
    private fun waitForCompose() {
        Thread.sleep(1_100)
        advance(320)
    }

    /** Whether the pink dot is anywhere above the title of the views. */
    private fun composeDotsAreShown(): Boolean {
        val picture = picture(root)
        val pink = root.context.getColor(R.color.pink)
        return (240 until 740).any { picture.getPixel(500, it) == pink }
    }

    @Test
    fun `hides and shows both versions`() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val activity = Robolectric.buildActivity(SampleActivity::class.java).setup().get()
        root = activity.window.decorView
        advance(480)
        save("shown")
        val view = activity.findViewById<DotsProgressIndicator>(R.id.dots_set_size)
        val dots = picture(view)
        // The last of 8 dots has the last of the 4 colors.
        val pink = activity.getColor(R.color.pink)
        assertTrue((0 until dots.height).any { dots.getPixel(dots.width - 20, it) == pink })

        tapButton()
        advance(800)
        assertEquals(View.VISIBLE, view.visibility)
        advance(400)
        assertEquals(View.GONE, view.visibility)
        assertTrue(composeDotsAreShown())
        waitForCompose()
        assertFalse(composeDotsAreShown())
        save("hidden")

        tapButton()
        advance(1_200)
        assertEquals(View.VISIBLE, view.visibility)
        waitForCompose()
        assertTrue(composeDotsAreShown())
        save("shown-again")
    }
}
