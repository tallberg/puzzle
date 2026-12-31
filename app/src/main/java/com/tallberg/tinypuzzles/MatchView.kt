package com.tallberg.tinypuzzles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
 * Matching board: drop zones on the left, draggable tokens in the tray on the right.
 * A token dropped on a matching zone with room snaps in; anywhere else it glides back to the tray.
 */
class MatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onPicked: (() -> Unit)? = null
    var onMatched: (() -> Unit)? = null
    var onMissed: (() -> Unit)? = null
    var onCompleted: (() -> Unit)? = null

    /** Space kept free in the top-right corner for overlay buttons. */
    var reservedCorner = 0f

    private class Slot(val spec: SlotSpec, val x: Float, val y: Float) {
        val held = mutableListOf<Token>()
    }

    private class Token(val spec: TokenSpec, val homeX: Float, val homeY: Float) {
        var x = homeX
        var y = homeY
        var scale = 1f
        var goalScale = 1f
        var slot: Slot? = null
        var goalX = homeX
        var goalY = homeY
        val placed get() = slot != null
    }

    private val density = resources.displayMetrics.density
    private var makeRound: ((Random) -> MatchRound)? = null
    private var seed = 0L
    private val boardRect = RectF()
    private val trayRect = RectF()
    private var slots = listOf<Slot>()
    private var tokens = mutableListOf<Token>()
    private var shapeSize = 0f
    private var trayScale = 1f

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
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26000000 }

    /** Starts a fresh round; [round] is called again with the same seed if the view is resized. */
    fun newRound(round: (Random) -> MatchRound) {
        makeRound = round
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
        val make = makeRound ?: return
        if (width == 0 || height == 0) return
        val rnd = Random(seed)
        val round = make(rnd)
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

        val boardGrid = grid(round.slots.size, boardRect)
        shapeSize = min(boardGrid.cellW, boardGrid.cellH) * 0.72f
        slots = round.slots.mapIndexed { i, spec ->
            val (x, y) = boardGrid.center(i)
            Slot(spec, x, y)
        }

        val specs = round.tokens.shuffled(rnd)
        val trayGrid = grid(specs.size, trayRect)
        trayScale = (min(trayGrid.cellW, trayGrid.cellH) * 0.8f / shapeSize).coerceAtMost(1f)
        tokens = specs.mapIndexed { i, spec ->
            val (x, y) = trayGrid.center(i)
            Token(spec, x, y).apply {
                scale = trayScale
                goalScale = trayScale
            }
        }.toMutableList()
    }

    private class Grid(val rect: RectF, val cols: Int, val rows: Int, val n: Int) {
        val cellW = rect.width() / cols
        val cellH = rect.height() / rows

        fun center(i: Int): Pair<Float, Float> {
            val row = i / cols
            val inRow = if (row == rows - 1) n - row * cols else cols
            val offset = (cols - inRow) * cellW / 2
            return rect.left + offset + cellW * (i % cols + 0.5f) to rect.top + cellH * (row + 0.5f)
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
        val slot = slots
            .filter { it.spec.key == t.spec.key && it.held.size < it.spec.capacity }
            .minByOrNull { hypot(t.x - it.x, t.y - it.y) }
            ?.takeIf { hypot(t.x - it.x, t.y - it.y) < near }
        if (slot != null) {
            place(t, slot)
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

    /** Single-item zones centre the token; larger zones line their tokens up side by side. */
    private fun place(t: Token, slot: Slot) {
        t.slot = slot
        slot.held += t
        val cap = slot.spec.capacity
        if (cap == 1) {
            t.goalScale = 1f
            t.goalX = slot.x
            t.goalY = slot.y
            return
        }
        val scale = 0.85f / (cap + 0.3f)
        val k = slot.held.size - 1
        t.goalScale = scale
        t.goalX = slot.x + (k - (cap - 1) / 2f) * shapeSize * scale * 0.95f
        t.goalY = slot.y + shapeSize * 0.12f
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
            canvas.save()
            canvas.translate(s.x, s.y)
            s.spec.draw(canvas, shapeSize)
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
            val s = t.scale * (1f + bounce)
            canvas.save()
            canvas.translate(t.x, t.y)
            canvas.scale(s, s)
            if (!t.placed) {
                val lift = if (t === dragging) 8 * density else 3 * density
                canvas.drawOval(-shapeSize * 0.36f + lift / 2, shapeSize * 0.38f + lift, shapeSize * 0.36f + lift / 2, shapeSize * 0.5f + lift, shadowPaint)
            }
            t.spec.draw(canvas, shapeSize)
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
            val gx = if (t.placed) t.goalX else t.homeX
            val gy = if (t.placed) t.goalY else t.homeY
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
