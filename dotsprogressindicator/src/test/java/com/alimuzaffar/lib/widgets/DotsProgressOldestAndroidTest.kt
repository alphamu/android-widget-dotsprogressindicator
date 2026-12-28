package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class DotsProgressOldestAndroidTest {
    @Test
    fun `bounces and hides`() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = object : DotsProgressIndicator(activity) {
            // Robolectric wrongly says the window is gone.
            override fun getWindowVisibility() = VISIBLE
        }
        activity.setContentView(view)
        val canvas = Canvas(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888))
        repeat(5) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            view.draw(canvas)
        }
        view.createAccessibilityNodeInfo()
        view.visibility = View.GONE
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100))
        assertEquals(View.GONE, view.visibility)
    }
}
