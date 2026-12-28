package com.tallberg.tinypuzzles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shape-matching board: faint outlines on the left, coloured shapes in the tray on the right.
 * A shape dropped on its own outline snaps in; anywhere else it glides back to the tray.
 */
class ShapesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onPicked: (() -> Unit)? = null
    var onMatched: (() -> Unit)? = null
    var onMissed: (() -> Unit)? = null
    var onCompleted: (() -> Unit)? = null

    /** Space kept free in the top-right corner for overlay buttons. */
    var reservedCorner = 0f

    private class Slot(val kind: ShapeKind, val x: Float, val y: Float)

    private class Token(val kind: ShapeKind, val homeX: Float, val homeY: Float, val target: Slot) {
        var x = homeX
        var y = homeY
        var scale = 1f
        var goalScale = 1f
        var placed = false
    }

    private val density = resources.displayMetrics.density
    private var count = 0
    private var seed = 0L
    private val boardRect = RectF()
    private val trayRect = RectF()
    private var slots = listOf<Slot>()
    private var tokens = mutableListOf<Token>()
    private var shapeSize = 0f
    private var trayScale = 1f
    private val paths = mutableMapOf<ShapeKind, Path>()

    private var dragging: Token? = null
    private var dragPointer = -1
    private var dragDx = 0f
    private var dragDy = 0f

    private var complete = false
    private var celebrateStart = 0L
    private var lastFrame = 0L
    private val confetti = Confetti(density)

    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(6 * density, 0f, 2 * density, 0x30000000)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slotFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slotStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4 * density
        strokeJoin = Paint.Join.ROUND
        pathEffect = DashPathEffect(floatArrayOf(12 * density, 8 * density), 0f)
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4 * density
        strokeJoin = Paint.Join.ROUND
        color = 0xCCFFFFFF.toInt()
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }

    fun newRound(count: Int) {
        this.count = count.coerceIn(1, ShapeKind.entries.size)
        seed = System.nanoTime()
        complete = false
        celebrateStart = 0L
        confetti.clear()
        dragging = null
        build()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        build()
    }

    private fun build() {
        if (count == 0 || width == 0 || height == 0) return
        val rnd = Random(seed)
        val pad = 16 * density
        val w = width.toFloat()
        val h = height.toFloat()
        if (w >= h) {
            boardRect.set(pad, pad, w * 0.6f, h - pad)
            trayRect.set(w * 0.6f + pad, pad + reservedCorner, w - pad, h - pad)
        } else {
            boardRect.set(pad, pad + reservedCorner, w - pad, h * 0.55f)
            trayRect.set(pad, h * 0.55f + pad, w - pad, h - pad)
        }

        val kinds = ShapeKind.entries.shuffled(rnd).take(count)
        val boardGrid = grid(count, boardRect)
        shapeSize = min(boardGrid.cellW, boardGrid.cellH) * 0.72f
        paths.clear()
        kinds.forEach { paths[it] = it.path(shapeSize) }
        slots = kinds.mapIndexed { i, k -> boardGrid.center(i, k) }

        val trayGrid = grid(count, trayRect)
        trayScale = (min(trayGrid.cellW, trayGrid.cellH) * 0.8f / shapeSize).coerceAtMost(1f)
        tokens = slots.shuffled(rnd).mapIndexed { i, slot ->
            val home = trayGrid.center(i, slot.kind)
            Token(slot.kind, home.x, home.y, slot).apply {
                scale = trayScale
                goalScale = trayScale
            }
        }.toMutableList()
    }

    private class Grid(val rect: RectF, val cols: Int, val rows: Int, val n: Int) {
        val cellW = rect.width() / cols
        val cellH = rect.height() / rows

        fun center(i: Int, kind: ShapeKind): Slot {
            val row = i / cols
            val inRow = if (row == rows - 1) n - row * cols else cols
            val offset = (cols - inRow) * cellW / 2
            return Slot(kind, rect.left + offset + cellW * (i % cols + 0.5f), rect.top + cellH * (row + 0.5f))
        }
    }

    /** Picks the column count that gives the largest square cells. */
    private fun grid(n: Int, rect: RectF): Grid {
        var best = Grid(rect, 1, n, n)
        var bestSize = 0f
        for (cols in 1..n) {
            val g = Grid(rect, cols, ceil(n / cols.toFloat()).toInt(), n)
            val size = min(g.cellW, g.cellH)
            if (size > bestSize) {
                bestSize = size
                best = g
            }
        }
        return best
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (complete || tokens.isEmpty()) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (dragging != null) return true
                val i = e.actionIndex
                val t = tokenAt(e.getX(i), e.getY(i)) ?: return true
                dragging = t
                dragPointer = e.getPointerId(i)
                val grow = 1.1f / t.scale
                dragDx = (t.x - e.getX(i)) * grow
                dragDy = (t.y - e.getY(i)) * grow
                t.goalScale = 1.1f
                tokens.remove(t)
                tokens.add(t)
                onPicked?.invoke()
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val t = dragging ?: return true
                val i = e.findPointerIndex(dragPointer)
                if (i < 0) return true
                t.x = (e.getX(i) + dragDx).coerceIn(0f, width.toFloat())
                t.y = (e.getY(i) + dragDy).coerceIn(0f, height.toFloat())
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val t = dragging ?: return true
                if (e.actionMasked == MotionEvent.ACTION_POINTER_UP &&
                    e.getPointerId(e.actionIndex) != dragPointer
                ) return true
                dragging = null
                dragPointer = -1
                drop(t)
            }
        }
        return true
    }

    private fun tokenAt(x: Float, y: Float): Token? {
        val reach = shapeSize * 0.6f
        return tokens.asReversed().firstOrNull { t ->
            !t.placed && abs(x - t.x) <= reach * t.scale + 10 * density && abs(y - t.y) <= reach * t.scale + 10 * density
        }
    }

    private fun drop(t: Token) {
        val near = shapeSize * 0.55f
        if (hypot(t.x - t.target.x, t.y - t.target.y) < near) {
            t.placed = true
            t.goalScale = 1f
            tokens.remove(t)
            tokens.add(0, t)
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onMatched?.invoke()
            if (tokens.all { it.placed }) {
                complete = true
                onCompleted?.invoke()
            }
        } else {
            if (slots.any { hypot(t.x - it.x, t.y - it.y) < near }) onMissed?.invoke()
            t.goalScale = trayScale
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (slots.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 16f else (now - lastFrame).coerceIn(1, 50).toFloat()
        lastFrame = now
        var animating = step(dt)

        val r = 18 * density
        canvas.drawRoundRect(boardRect, r, r, boardPaint)

        for (s in slots) {
            val path = paths[s.kind] ?: continue
            canvas.save()
            canvas.translate(s.x, s.y)
            slotFill.color = (s.kind.color and 0x00FFFFFF) or 0x30000000
            slotStroke.color = (s.kind.color and 0x00FFFFFF) or 0xB0000000.toInt()
            canvas.drawPath(path, slotFill)
            canvas.drawPath(path, slotStroke)
            canvas.restore()
        }

        if (complete && !animating && celebrateStart == 0L) {
            celebrateStart = now
            confetti.spawn(width, height)
        }
        val bounce = if (celebrateStart != 0L) {
            val t = (now - celebrateStart) / 1000f
            if (t < 3f) animating = true
            0.12f * sin(t * 8f) * exp(-t * 1.2f)
        } else 0f

        for (t in tokens) {
            val path = paths[t.kind] ?: continue
            val s = t.scale * (1f + bounce)
            canvas.save()
            canvas.translate(t.x, t.y)
            canvas.scale(s, s)
            if (!t.placed) {
                val lift = if (t === dragging) 8 * density else 3 * density
                canvas.save()
                canvas.translate(lift / 2, lift)
                canvas.drawPath(path, shadowPaint)
                canvas.restore()
            }
            fillPaint.color = t.kind.color
            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, edgePaint)
            canvas.restore()
        }

        if (confetti.isActive) {
            confetti.draw(canvas)
            animating = true
        }
        if (animating) postInvalidateOnAnimation() else lastFrame = 0L
    }

    /** Eases scale and position toward their goals; returns true while anything moves. */
    private fun step(dt: Float): Boolean {
        var moving = false
        val f = 1f - exp(-dt / 45f)
        for (t in tokens) {
            if (abs(t.scale - t.goalScale) > 0.002f) {
                t.scale += (t.goalScale - t.scale) * f
                moving = true
            } else t.scale = t.goalScale
            if (t === dragging) continue
            val gx = if (t.placed) t.target.x else t.homeX
            val gy = if (t.placed) t.target.y else t.homeY
            if (abs(t.x - gx) > 0.5f || abs(t.y - gy) > 0.5f) {
                t.x += (gx - t.x) * f
                t.y += (gy - t.y) * f
                moving = true
            } else {
                t.x = gx
                t.y = gy
            }
        }
        confetti.step(dt, height)
        return moving
    }
}
