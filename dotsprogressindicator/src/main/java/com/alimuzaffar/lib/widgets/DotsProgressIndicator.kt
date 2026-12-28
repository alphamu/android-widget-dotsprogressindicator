package com.alimuzaffar.lib.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ProgressBar
import com.alimuzaffar.lib.widgets.dotsprogressindicator.R
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

/**
 * An indeterminate progress indicator that shows bouncing dots.
 *
 * The dots bounce while the view is visible. [setVisibility] waits for the time given by the
 * `visibilityChangeDelay` attribute, so that the view does not flicker when the work it stands for
 * takes only a moment.
 */
public open class DotsProgressIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : View(context, attrs, defStyleAttr, defStyleRes) {

    private val density = resources.displayMetrics.density
    private val dotCount: Int
    private val spacing: Float

    /** Null to make the dots as large as fits. */
    private val fixedDiameter: Float?
    private val colors: IntArray
    private val visibilityChangeDelay: Long

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Time between the first bounce of a dot and that of the next, in milliseconds. */
    private val stagger: Int

    /** The time until everything repeats. */
    private val period: Int

    // These are null while the superclass constructor runs, which already calls some of the
    // methods below.
    private var animator: ValueAnimator? = null
    private var pendingVisibility: Int? = null
    private val applyPending = Runnable { applyPendingVisibility() }

    init {
        val ta = context.obtainStyledAttributes(
            attrs, R.styleable.DotsProgressIndicator, defStyleAttr, defStyleRes,
        )
        try {
            dotCount = ta.getInt(R.styleable.DotsProgressIndicator_numberOfDots, 3).coerceAtLeast(1)
            spacing = ta.getDimension(R.styleable.DotsProgressIndicator_dotsSpacing, 4 * density)
            // The values are those of the dotsMode attribute.
            val isSizeSet = ta.getInt(R.styleable.DotsProgressIndicator_dotsMode, 0) == 1
            fixedDiameter = if (!isSizeSet) null else {
                ta.getDimension(R.styleable.DotsProgressIndicator_dotsDiameter, 0f)
            }
            colors = readColors(ta.getResourceId(R.styleable.DotsProgressIndicator_dotColors, 0))
            visibilityChangeDelay =
                ta.getInt(R.styleable.DotsProgressIndicator_visibilityChangeDelay, 1000).toLong()
        } finally {
            ta.recycle()
        }
        stagger = BOUNCE / dotCount
        period = BOUNCES * BOUNCE + stagger * (dotCount - 1)
        if (importantForAccessibility == IMPORTANT_FOR_ACCESSIBILITY_AUTO) {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        }
    }

    private fun readColors(arrayId: Int): IntArray {
        val default = intArrayOf(Color.RED, Color.BLUE, Color.GREEN)
        if (arrayId == 0) return default
        val array = resources.obtainTypedArray(arrayId)
        try {
            if (array.length() == 0) return default
            return IntArray(array.length()) { array.getColor(it, default[it % default.size]) }
        } finally {
            array.recycle()
        }
    }

    // region Visibility

    /**
     * Changes the visibility after the time given by `visibilityChangeDelay`, unless it is set back
     * before that. Until then [getVisibility] returns the current one.
     *
     * While the view is not attached to a window, hiding it takes effect at once, and the delay for
     * showing it starts when it is attached.
     */
    override fun setVisibility(visibility: Int) {
        if (visibility == (pendingVisibility ?: this.visibility)) return
        removeCallbacks(applyPending)
        pendingVisibility = visibility
        when {
            visibility == this.visibility -> pendingVisibility = null
            visibilityChangeDelay <= 0 -> applyPendingVisibility()
            isAttachedToWindow -> postDelayed(applyPending, visibilityChangeDelay)
            visibility != VISIBLE -> applyPendingVisibility()
        }
    }

    private fun applyPendingVisibility() {
        val visibility = pendingVisibility ?: return
        pendingVisibility = null
        super.setVisibility(visibility)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (pendingVisibility != null) postDelayed(applyPending, visibilityChangeDelay)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(applyPending)
        // Nobody sees the view, so there is nothing to wait for.
        applyPendingVisibility()
        stopAnimation()
    }

    // Also called when the view is attached.
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateAnimation()
    }

    // Also called when the visibility of a parent changes.
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimation()
    }

    // endregion

    // region Animation

    private fun updateAnimation() {
        val isSeen = isAttachedToWindow && windowVisibility == VISIBLE && isShown
        if (isSeen && !isInEditMode && areAnimationsOn()) startAnimation() else stopAnimation()
    }

    private fun areAnimationsOn() = Settings.Global.getFloat(
        context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
    ) != 0f

    private fun startAnimation() {
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = period.toLong()
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { invalidate() }
            start()
        }
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    /** How high a dot is, from 0 to 1, at a time in milliseconds after the start of the period. */
    private fun bounce(dot: Int, time: Float): Float {
        val sinceStart = time - dot * stagger
        if (sinceStart <= 0 || sinceStart >= BOUNCES * BOUNCE) return 0f
        val timeLeft = 1 - sinceStart % BOUNCE / BOUNCE
        // Fast on the way up and slow on the way down.
        val progress = 1 - timeLeft * timeLeft
        return 1 - abs(2 * progress - 1)
    }

    // endregion

    // region Size and drawing

    private fun diameter(contentWidth: Int, contentHeight: Int): Float {
        if (fixedDiameter != null) return fixedDiameter
        val fitting = (contentWidth - spacing * (dotCount - 1)) / dotCount
        return min(fitting, contentHeight / 2f).coerceAtLeast(0f)
    }

    private fun totalWidth(diameter: Float) = diameter * dotCount + spacing * (dotCount - 1)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val horizontal = paddingLeft + paddingRight
        val vertical = paddingTop + paddingBottom
        val natural = if (fixedDiameter != null) totalWidth(fixedDiameter) else 50 * density
        val width = resolveSize(
            maxOf(ceil(natural).toInt() + horizontal, suggestedMinimumWidth), widthMeasureSpec,
        )
        // A dot jumps as high as it is large.
        val contentHeight = ceil(2 * diameter(width - horizontal, Int.MAX_VALUE)).toInt()
        val height = maxOf(contentHeight + vertical, suggestedMinimumHeight)
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val contentWidth = width - paddingLeft - paddingRight
        val contentHeight = height - paddingTop - paddingBottom
        val diameter = diameter(contentWidth, contentHeight)
        val radius = diameter / 2
        val left = paddingLeft + (contentWidth - totalWidth(diameter)) / 2 + radius
        val bottom = paddingTop + contentHeight / 2f + radius
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val time = (animator?.animatedFraction ?: 0f) * period
        for (dot in 0 until dotCount) {
            val position = if (isRtl) dotCount - 1 - dot else dot
            paint.color = colors[dot % colors.size]
            canvas.drawCircle(
                left + position * (diameter + spacing),
                bottom - bounce(dot, time) * diameter,
                radius,
                paint,
            )
        }
    }

    // endregion

    /** Screen readers announce this as a progress bar, without a value. */
    override fun getAccessibilityClassName(): CharSequence = ProgressBar::class.java.name

    private companion object {
        /** The duration of a bounce in milliseconds, and how many a dot makes before it rests. */
        const val BOUNCE = 600
        const val BOUNCES = 2
    }
}
