package com.alimuzaffar.lib.widgets.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest

/** The duration of a bounce in milliseconds, and how many a dot makes before it rests. */
private const val BOUNCE = 600
private const val BOUNCES = 2

/** After this many frames that were not drawn the dots are taken to be hidden. */
private const val MAX_FRAMES_NOT_DRAWN = 2

/** Keeps the time of a [DotsProgressIndicator], from which the position of every dot follows. */
internal class DotsProgressState(dotCount: Int) {
    /** Time between the first bounce of a dot and that of the next, in milliseconds. */
    private val stagger = BOUNCE / dotCount

    /** The time until everything repeats. */
    private val period = BOUNCES * BOUNCE + stagger * (dotCount - 1)

    /** Milliseconds since the start of the period. */
    private var time by mutableFloatStateOf(0f)
    private val drawn = Channel<Unit>(Channel.CONFLATED)
    private var framesNotDrawn = 0

    /** To be called when the dots were drawn. */
    fun onDrawn() {
        framesNotDrawn = 0
        drawn.trySend(Unit)
    }

    /** How high a dot is, from 0 to 1. */
    fun bounce(dot: Int): Float {
        val sinceStart = time - dot * stagger
        if (sinceStart <= 0 || sinceStart >= BOUNCES * BOUNCE) return 0f
        val timeLeft = 1 - sinceStart % BOUNCE / BOUNCE
        // Fast on the way up and slow on the way down.
        val progress = 1 - timeLeft * timeLeft
        return 1 - abs(2 * progress - 1)
    }

    suspend fun run() {
        val motion = coroutineContext[MotionDurationScale]
        snapshotFlow { motion?.scaleFactor ?: 1f }.collectLatest { scale ->
            time = 0f
            if (scale != 0f) bounceForever(scale)
        }
    }

    private suspend fun bounceForever(scale: Float) {
        var previous = awaitFrame()
        while (true) {
            val now = awaitFrame()
            val next = (time + (now - previous) / 1_000_000f / scale) % period
            previous = now
            // The same time would not be drawn again.
            if (next == time) continue
            time = next
            // Compose keeps producing frames when only a View around it is hidden. Without this
            // the animation would go on there. Waiting for every single drawing would halve the
            // frame rate whenever a frame is drawn a little late.
            if (++framesNotDrawn > MAX_FRAMES_NOT_DRAWN) {
                drawn.tryReceive() // from an earlier frame
                drawn.receive()
            }
        }
    }

    /** Lets UI tests treat this as an endless animation, or they would wait for its end. */
    private suspend fun awaitFrame(): Long {
        val policy = coroutineContext[InfiniteAnimationPolicy]
        return if (policy == null) withFrameNanos { it }
        else policy.onInfiniteOperation { withFrameNanos { it } }
    }
}
