package com.tallberg.tinypuzzles

import android.content.Context
import android.graphics.Bitmap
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
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Jigsaw board for toddlers: a faint "ghost" of the picture shows where pieces go,
 * pieces wait (shrunk) in a tray and snap into place generously when dropped nearby.
 */
class PuzzleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onPiecePicked: (() -> Unit)? = null
    var onPieceSnapped: (() -> Unit)? = null
    var onCompleted: (() -> Unit)? = null

    /** Space kept free of pieces in the top-right corner for overlay buttons. */
    var reservedCorner = 0f

    private class Piece(
        val bitmap: Bitmap,
        val shadow: Bitmap,
        val outline: Path,
        val targetX: Float,
        val targetY: Float,
    ) {
        var x = 0f
        var y = 0f
        var scale = 1f
        var goalScale = 1f
        var placed = false
    }

    private class Confetti(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var angle: Float, val spin: Float, val color: Int, val size: Float,
    )

    private val density = resources.displayMetrics.density

    private var source: Bitmap? = null
    private var cols = 2
    private var rows = 2
    private var seed = 0L

    private var board: Bitmap? = null
    private val boardRect = RectF()
    private val trayRect = RectF()
    private var pieces = mutableListOf<Piece>()
    private var pieceW = 0f
    private var pieceH = 0f
    private var margin = 0f
    private var trayScale = 1f

    private var dragging: Piece? = null
    private var dragPointer = -1
    private var dragDx = 0f
    private var dragDy = 0f

    private var complete = false
    private var celebrateStart = 0L
    private val confetti = mutableListOf<Confetti>()
    private var lastFrame = 0L

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ghostPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 95 }
    private val shadowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { color = 0x40000000 }
    private val boardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(6 * density, 0f, 2 * density, 0x30000000)
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = 0xE6FFFFFF.toInt()
        strokeJoin = Paint.Join.ROUND
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = 0x99A07850.toInt()
        pathEffect = DashPathEffect(floatArrayOf(8 * density, 6 * density), 0f)
    }
    private val confettiPaint = Paint(Paint.ANTI_ALIAS_FLAG)


    fun setPuzzle(bitmap: Bitmap, cols: Int, rows: Int) {
        source = bitmap
        this.cols = cols
        this.rows = rows
        restart()
    }

    fun restart() {
        seed = System.nanoTime()
        complete = false
        confetti.clear()
        dragging = null
        build()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        build()
    }

    private fun build() {
        val src = source ?: return
        if (width == 0 || height == 0) return
        val rnd = Random(seed)
        val pad = 16 * density
        val w = width.toFloat()
        val h = height.toFloat()

        val area: RectF
        if (w >= h) {
            area = RectF(pad, pad, w * 0.62f, h - pad)
            trayRect.set(w * 0.62f + pad, pad + reservedCorner, w - pad, h - pad)
        } else {
            area = RectF(pad, pad + reservedCorner, w - pad, h * 0.58f)
            trayRect.set(pad, h * 0.58f + pad, w - pad, h - pad)
        }

        val aspect = src.width.toFloat() / src.height
        var bw = area.width()
        var bh = bw / aspect
        if (bh > area.height()) {
            bh = area.height()
            bw = bh * aspect
        }
        val pw = floor(bw / cols).toInt()
        val ph = floor(bh / rows).toInt()
        if (pw <= 0 || ph <= 0) return
        bw = (pw * cols).toFloat()
        bh = (ph * rows).toFloat()
        boardRect.set(area.centerX() - bw / 2, area.centerY() - bh / 2, area.centerX() + bw / 2, area.centerY() + bh / 2)

        val scaled = Bitmap.createScaledBitmap(src, pw * cols, ph * rows, true)
        board = scaled
        pieceW = pw.toFloat()
        pieceH = ph.toFloat()
        val knob = 0.22f * min(pw, ph)
        margin = knob * 1.1f + 3 * density

        // +1: knob belongs to the upper/left piece, -1: to the lower/right piece.
        val hEdge = Array(rows + 1) { IntArray(cols) { if (rnd.nextBoolean()) 1 else -1 } }
        val vEdge = Array(rows) { IntArray(cols + 1) { if (rnd.nextBoolean()) 1 else -1 } }

        val size = ceil(pw + 2 * margin).toInt() to ceil(ph + 2 * margin).toInt()
        val newPieces = mutableListOf<Piece>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val top = if (r == 0) 0 else -hEdge[r][c]
                val bottom = if (r == rows - 1) 0 else hEdge[r + 1][c]
                val left = if (c == 0) 0 else -vEdge[r][c]
                val right = if (c == cols - 1) 0 else vEdge[r][c + 1]
                val path = piecePath(pieceW, pieceH, margin, knob, top, right, bottom, left)

                val bmp = Bitmap.createBitmap(size.first, size.second, Bitmap.Config.ARGB_8888)
                val cv = Canvas(bmp)
                cv.save()
                cv.clipPath(path)
                cv.drawBitmap(scaled, margin - c * pw, margin - r * ph, bitmapPaint)
                cv.restore()
                cv.drawPath(path, edgePaint)

                newPieces += Piece(
                    bitmap = bmp,
                    shadow = bmp.extractAlpha(),
                    outline = path,
                    targetX = boardRect.left + c * pw + pw / 2f,
                    targetY = boardRect.top + r * ph + ph / 2f,
                )
            }
        }
        pieces = newPieces
        scatter(rnd)
    }

    private fun scatter(rnd: Random) {
        val n = pieces.size
        val fullW = pieceW + margin
        val fullH = pieceH + margin
        var bestCols = 1
        var bestScore = 0f
        for (gc in 1..n) {
            val gr = ceil(n / gc.toFloat()).toInt()
            val score = min(trayRect.width() / gc / fullW, trayRect.height() / gr / fullH)
            if (score > bestScore) {
                bestScore = score
                bestCols = gc
            }
        }
        trayScale = (bestScore * 0.95f).coerceIn(0.45f, 1f)
        val gridCols = bestCols
        val gridRows = ceil(n / gridCols.toFloat()).toInt()
        val cellW = trayRect.width() / gridCols
        val cellH = trayRect.height() / gridRows
        pieces.shuffled(rnd).forEachIndexed { i, p ->
            val gx = i % gridCols
            val gy = i / gridCols
            val jitterX = (rnd.nextFloat() - 0.5f) * cellW * 0.15f
            val jitterY = (rnd.nextFloat() - 0.5f) * cellH * 0.15f
            p.x = trayRect.left + cellW * (gx + 0.5f) + jitterX
            p.y = trayRect.top + cellH * (gy + 0.5f) + jitterY
            p.scale = trayScale
            p.goalScale = trayScale
            p.placed = false
        }
    }

    private fun piecePath(
        pw: Float, ph: Float, m: Float, k: Float,
        top: Int, right: Int, bottom: Int, left: Int,
    ): Path = Path().apply {
        moveTo(m, m)
        edge(this, m, m, m + pw, m, 0f, -1f, top * k)
        edge(this, m + pw, m, m + pw, m + ph, 1f, 0f, right * k)
        edge(this, m + pw, m + ph, m, m + ph, 0f, 1f, bottom * k)
        edge(this, m, m + ph, m, m, -1f, 0f, left * k)
        close()
    }

    /** Straight edge with an optional knob (h > 0 outward bump, h < 0 socket) centred on it. */
    private fun edge(p: Path, x0: Float, y0: Float, x1: Float, y1: Float, nx: Float, ny: Float, h: Float) {
        if (h == 0f) {
            p.lineTo(x1, y1)
            return
        }
        val len = hypot(x1 - x0, y1 - y0)
        val ux = (x1 - x0) / len
        val uy = (y1 - y0) / len
        val k = abs(h)
        val mid = len / 2
        fun px(a: Float, s: Float) = x0 + ux * (mid + a * k) + nx * h * s
        fun py(a: Float, s: Float) = y0 + uy * (mid + a * k) + ny * h * s
        p.lineTo(px(-0.5f, 0f), py(-0.5f, 0f))
        p.cubicTo(px(-0.3f, 0.4f), py(-0.3f, 0.4f), px(-0.95f, 1.05f), py(-0.95f, 1.05f), px(0f, 1.05f), py(0f, 1.05f))
        p.cubicTo(px(0.95f, 1.05f), py(0.95f, 1.05f), px(0.3f, 0.4f), py(0.3f, 0.4f), px(0.5f, 0f), py(0.5f, 0f))
        p.lineTo(x1, y1)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (complete || pieces.isEmpty()) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (dragging != null) return true
                val i = e.actionIndex
                val p = pieceAt(e.getX(i), e.getY(i)) ?: return true
                dragging = p
                dragPointer = e.getPointerId(i)
                val grow = 1.08f / p.scale
                dragDx = (p.x - e.getX(i)) * grow
                dragDy = (p.y - e.getY(i)) * grow
                p.goalScale = 1.08f
                pieces.remove(p)
                pieces.add(p)
                onPiecePicked?.invoke()
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val p = dragging ?: return true
                val i = e.findPointerIndex(dragPointer)
                if (i < 0) return true
                p.x = (e.getX(i) + dragDx).coerceIn(0f, width.toFloat())
                p.y = (e.getY(i) + dragDy).coerceIn(0f, height.toFloat())
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val p = dragging ?: return true
                if (e.actionMasked == MotionEvent.ACTION_POINTER_UP &&
                    e.getPointerId(e.actionIndex) != dragPointer
                ) return true
                dragging = null
                dragPointer = -1
                drop(p)
            }
        }
        return true
    }

    private fun pieceAt(x: Float, y: Float): Piece? {
        val slop = 10 * density
        return pieces.asReversed().firstOrNull { p ->
            !p.placed &&
                abs(x - p.x) <= (pieceW / 2 + margin * 0.7f) * p.scale + slop &&
                abs(y - p.y) <= (pieceH / 2 + margin * 0.7f) * p.scale + slop
        }
    }

    private fun drop(p: Piece) {
        val snapRadius = 0.4f * min(pieceW, pieceH)
        if (hypot(p.x - p.targetX, p.y - p.targetY) < snapRadius) {
            p.placed = true
            p.goalScale = 1f
            pieces.remove(p)
            pieces.add(pieces.count { it.placed }, p)
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onPieceSnapped?.invoke()
            if (pieces.all { it.placed }) {
                complete = true
                celebrateStart = 0L
                onCompleted?.invoke()
            }
        } else {
            p.goalScale = if (trayRect.contains(p.x, p.y)) trayScale else 1f
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val img = board ?: return
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 16f else (now - lastFrame).coerceIn(1, 50).toFloat()
        lastFrame = now
        var animating = step(dt)

        val r = 14 * density
        val bg = RectF(boardRect).apply { inset(-8 * density, -8 * density) }

        val allHome = complete && !animating
        if (allHome && celebrateStart == 0L) {
            celebrateStart = now
            spawnConfetti()
        }

        if (celebrateStart != 0L) {
            val t = (now - celebrateStart) / 1000f
            val pulse = 1f + 0.05f * sin(t * 7f) * exp(-t * 1.5f)
            canvas.save()
            canvas.scale(pulse, pulse, boardRect.centerX(), boardRect.centerY())
            canvas.drawRoundRect(bg, r, r, boardBgPaint)
            canvas.drawBitmap(img, null, boardRect, bitmapPaint)
            canvas.restore()
            if (t < 3f) animating = true
        } else {
            canvas.drawRoundRect(bg, r, r, boardBgPaint)
            canvas.drawBitmap(img, null, boardRect, ghostPaint)
            for (p in pieces) {
                canvas.save()
                canvas.translate(p.targetX - pieceW / 2 - margin, p.targetY - pieceH / 2 - margin)
                canvas.drawPath(p.outline, outlinePaint)
                canvas.restore()
            }
            for (p in pieces) drawPiece(canvas, p)
        }

        if (confetti.isNotEmpty()) {
            for (c in confetti) {
                confettiPaint.color = c.color
                canvas.save()
                canvas.translate(c.x, c.y)
                canvas.rotate(c.angle)
                canvas.drawRect(-c.size / 2, -c.size / 4, c.size / 2, c.size / 4, confettiPaint)
                canvas.restore()
            }
            animating = true
        }

        if (animating) postInvalidateOnAnimation() else lastFrame = 0L
    }

    private fun drawPiece(canvas: Canvas, p: Piece) {
        val bw = p.bitmap.width / 2f
        val bh = p.bitmap.height / 2f
        canvas.save()
        canvas.translate(p.x, p.y)
        canvas.scale(p.scale, p.scale)
        if (!p.placed) {
            val lift = if (p === dragging) 8 * density else 3 * density
            canvas.drawBitmap(p.shadow, -bw + lift / 2, -bh + lift, shadowPaint)
        }
        canvas.drawBitmap(p.bitmap, -bw, -bh, bitmapPaint)
        canvas.restore()
    }

    /** Advances eased animations; returns true while anything is still moving. */
    private fun step(dt: Float): Boolean {
        var moving = false
        val f = 1f - exp(-dt / 45f)
        for (p in pieces) {
            if (abs(p.scale - p.goalScale) > 0.002f) {
                p.scale += (p.goalScale - p.scale) * f
                moving = true
            } else p.scale = p.goalScale
            if (p.placed) {
                if (abs(p.x - p.targetX) > 0.5f || abs(p.y - p.targetY) > 0.5f) {
                    p.x += (p.targetX - p.x) * f
                    p.y += (p.targetY - p.y) * f
                    moving = true
                } else {
                    p.x = p.targetX
                    p.y = p.targetY
                }
            }
        }
        if (confetti.isNotEmpty()) {
            val s = dt / 1000f
            val g = 900 * density
            for (c in confetti) {
                c.vy += g * s * 0.35f
                c.x += c.vx * s
                c.y += c.vy * s
                c.angle += c.spin * s
            }
            confetti.removeAll { it.y > height + 40 * density }
        }
        return moving
    }

    private fun spawnConfetti() {
        val colors = intArrayOf(
            0xFFFF5C8A.toInt(), 0xFFFFD23F.toInt(), 0xFF4CB6F0.toInt(),
            0xFF7ED957.toInt(), 0xFFFF8A3D.toInt(), 0xFFB57EDC.toInt(),
        )
        val rnd = Random(SystemClock.uptimeMillis())
        repeat(140) {
            confetti += Confetti(
                x = rnd.nextFloat() * width,
                y = -rnd.nextFloat() * height * 0.6f,
                vx = (rnd.nextFloat() - 0.5f) * 160 * density,
                vy = rnd.nextFloat() * 120 * density,
                angle = rnd.nextFloat() * 360,
                spin = (rnd.nextFloat() - 0.5f) * 720,
                color = colors[rnd.nextInt(colors.size)],
                size = (10 + rnd.nextFloat() * 10) * density,
            )
        }
    }
}
