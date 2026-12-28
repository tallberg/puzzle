package com.tallberg.tinypuzzles

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.random.Random

/** Falling confetti used to celebrate a finished game. */
class Confetti(private val density: Float) {

    private class Bit(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var angle: Float, val spin: Float, val color: Int, val size: Float,
    )

    private val bits = mutableListOf<Bit>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val isActive: Boolean get() = bits.isNotEmpty()

    fun clear() = bits.clear()

    fun spawn(width: Int, height: Int) {
        val rnd = Random(System.nanoTime())
        repeat(140) {
            bits += Bit(
                x = rnd.nextFloat() * width,
                y = -rnd.nextFloat() * height * 0.6f,
                vx = (rnd.nextFloat() - 0.5f) * 160 * density,
                vy = rnd.nextFloat() * 120 * density,
                angle = rnd.nextFloat() * 360,
                spin = (rnd.nextFloat() - 0.5f) * 720,
                color = COLORS[rnd.nextInt(COLORS.size)],
                size = (10 + rnd.nextFloat() * 10) * density,
            )
        }
    }

    /** Advances by [dt] milliseconds; drops pieces that fell below [height]. */
    fun step(dt: Float, height: Int) {
        val s = dt / 1000f
        val g = 315 * density
        for (b in bits) {
            b.vy += g * s
            b.x += b.vx * s
            b.y += b.vy * s
            b.angle += b.spin * s
        }
        bits.removeAll { it.y > height + 40 * density }
    }

    fun draw(canvas: Canvas) {
        for (b in bits) {
            paint.color = b.color
            canvas.save()
            canvas.translate(b.x, b.y)
            canvas.rotate(b.angle)
            canvas.drawRect(-b.size / 2, -b.size / 4, b.size / 2, b.size / 4, paint)
            canvas.restore()
        }
    }

    private companion object {
        val COLORS = intArrayOf(
            0xFFFF5C8A.toInt(), 0xFFFFD23F.toInt(), 0xFF4CB6F0.toInt(),
            0xFF7ED957.toInt(), 0xFFFF8A3D.toInt(), 0xFFB57EDC.toInt(),
        )
    }
}
