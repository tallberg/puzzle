package com.tallberg.tinypuzzles

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

enum class ShapeKind(val color: Int) {
    CIRCLE(0xFFFF5C5C.toInt()),
    SQUARE(0xFF4CB6F0.toInt()),
    TRIANGLE(0xFF5CC94A.toInt()),
    STAR(0xFFFFC93C.toInt()),
    HEART(0xFFFF5C8A.toInt()),
    DIAMOND(0xFF9B6CF0.toInt());

    /** Outline of this shape centred on (0, 0), fitting a box of [size] x [size]. */
    fun path(size: Float): Path {
        val s = size / 2
        return Path().apply {
            when (this@ShapeKind) {
                CIRCLE -> addCircle(0f, 0f, s * 0.92f, Path.Direction.CW)
                SQUARE -> addRoundRect(RectF(-s * 0.82f, -s * 0.82f, s * 0.82f, s * 0.82f), s * 0.16f, s * 0.16f, Path.Direction.CW)
                TRIANGLE -> {
                    moveTo(0f, -s * 0.92f)
                    lineTo(s, s * 0.82f)
                    lineTo(-s, s * 0.82f)
                    close()
                }
                STAR -> {
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) s else s * 0.45f
                        val a = Math.toRadians(-90.0 + i * 36.0)
                        val x = (cos(a) * r).toFloat()
                        val y = (sin(a) * r).toFloat() + s * 0.08f
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                HEART -> {
                    moveTo(0f, s * 0.9f)
                    cubicTo(-s * 1.35f, 0f, -s * 0.7f, -s * 1.25f, 0f, -s * 0.5f)
                    cubicTo(s * 0.7f, -s * 1.25f, s * 1.35f, 0f, 0f, s * 0.9f)
                    close()
                }
                DIAMOND -> {
                    moveTo(0f, -s)
                    lineTo(s * 0.75f, 0f)
                    lineTo(0f, s)
                    lineTo(-s * 0.75f, 0f)
                    close()
                }
            }
        }
    }
}
