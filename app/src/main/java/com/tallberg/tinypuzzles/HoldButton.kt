package com.tallberg.tinypuzzles

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Round icon button that only fires after being held for [holdMillis], so toddlers can't
 * leave a game by accident. A ring fills while it is held; a short tap calls [onTap] instead.
 */
@SuppressLint("ViewConstructor")
class HoldButton(context: Context, iconRes: Int, private val color: Int, label: String) : View(context) {

    var holdMillis = 2000L
    var onHeld: (() -> Unit)? = null
    var onTap: (() -> Unit)? = null

    private val icon = context.getDrawable(iconRes)!!.mutate().apply { setTint(Color.WHITE) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x40FFFFFF
    }
    private val oval = RectF()
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        isClickable = true
        isFocusable = true
        contentDescription = label
        elevation = context.dp(4f).toFloat()
        outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        background = roundedBackground(color, 0f, oval = true)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val held = animator == null && progress >= 1f
                if (!held) {
                    cancel()
                    if (e.actionMasked == MotionEvent.ACTION_UP) onTap?.invoke()
                }
            }
        }
        return true
    }

    /** Accessibility clicks also need the long hold, so they only show the hint. */
    override fun performClick(): Boolean {
        super.performClick()
        onTap?.invoke()
        return true
    }

    private fun start() {
        cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = holdMillis
            interpolator = LinearInterpolator()
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    animator = null
                    performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    onHeld?.invoke()
                }
            })
            start()
        }
    }

    private fun cancel() {
        animator?.cancel()
        animator = null
        progress = 0f
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val stroke = w * 0.08f
        ring.strokeWidth = stroke
        track.strokeWidth = stroke
        oval.set(stroke, stroke, w - stroke, h - stroke)
        if (progress > 0f) {
            canvas.drawOval(oval, track)
            canvas.drawArc(oval, -90f, 360f * progress, false, ring)
        }
        val p = (w * 0.25f).toInt()
        icon.setBounds(p, p, width - p, height - p)
        icon.draw(canvas)
    }
}
