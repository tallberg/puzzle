package com.tallberg.tinypuzzles

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import kotlin.random.Random

/** A drop zone. A token matches it when their keys are equal; it holds up to [capacity] tokens. */
class SlotSpec(val key: Any, val capacity: Int, val draw: (Canvas, Float) -> Unit)

/** A draggable item, drawn centred on (0, 0) in a [size] x [size] box. */
class TokenSpec(val key: Any, val draw: (Canvas, Float) -> Unit)

class MatchRound(val slots: List<SlotSpec>, val tokens: List<TokenSpec>)

/** Drag-and-drop games that share [MatchView]. Each has four levels, easiest first. */
enum class MatchGame(val icon: Int, val label: Int) {
    SHAPES(R.drawable.ic_shapes, R.string.mode_shapes),
    SHADOWS(R.drawable.ic_shadows, R.string.mode_shadows),
    COLORS(R.drawable.ic_colors, R.string.mode_colors);

    val levels: Int get() = 4

    fun round(context: Context, level: Int, rnd: Random): MatchRound = when (this) {
        SHAPES -> shapes(level + 2, rnd)
        SHADOWS -> shadows(context, level + 2, rnd)
        COLORS -> {
            val (colors, each) = COLOR_LEVELS[level.coerceIn(0, COLOR_LEVELS.lastIndex)]
            colors(colors, each, rnd)
        }
    }
}

private val COLOR_LEVELS = listOf(2 to 2, 3 to 2, 3 to 3, 4 to 3)
private val BASKET_COLORS = listOf(0xFFFF5C5C, 0xFF4CB6F0, 0xFFFFC93C, 0xFF5CC94A).map { it.toInt() }
private val STICKERS = listOf(
    R.drawable.sticker_cat, R.drawable.sticker_duck, R.drawable.sticker_fish, R.drawable.sticker_car,
    R.drawable.sticker_rocket, R.drawable.sticker_house, R.drawable.sticker_tree, R.drawable.sticker_sun,
)
private const val SHADOW_COLOR = 0xFF5B5F7A.toInt()

private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
}
private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    colorFilter = PorterDuffColorFilter(SHADOW_COLOR, PorterDuff.Mode.SRC_IN)
    alpha = 150
}
private val box = RectF()

/** Builds [ShapeKind.path] once per size, since rounds redraw every frame while animating. */
private fun cachedPath(kind: ShapeKind): (Float) -> Path {
    var size = -1f
    var path = Path()
    return { s ->
        if (s != size) {
            size = s
            path = kind.path(s)
        }
        path
    }
}

private fun shapes(count: Int, rnd: Random): MatchRound {
    val kinds = ShapeKind.entries.shuffled(rnd).take(count)
    val slots = kinds.map { kind ->
        val path = cachedPath(kind)
        SlotSpec(kind, 1) { c, s ->
            fill.color = (kind.color and 0x00FFFFFF) or 0x30000000
            c.drawPath(path(s), fill)
            stroke.color = (kind.color and 0x00FFFFFF) or 0xB0000000.toInt()
            stroke.strokeWidth = s * 0.03f
            stroke.pathEffect = DashPathEffect(floatArrayOf(s * 0.09f, s * 0.06f), 0f)
            c.drawPath(path(s), stroke)
            stroke.pathEffect = null
        }
    }
    val tokens = kinds.map { kind ->
        val path = cachedPath(kind)
        TokenSpec(kind) { c, s ->
            fill.color = kind.color
            c.drawPath(path(s), fill)
            stroke.color = 0xCCFFFFFF.toInt()
            stroke.strokeWidth = s * 0.03f
            c.drawPath(path(s), stroke)
        }
    }
    return MatchRound(slots, tokens)
}

private fun shadows(context: Context, count: Int, rnd: Random): MatchRound {
    val picks = STICKERS.shuffled(rnd).take(count)
    val bitmaps = picks.associateWith { BitmapFactory.decodeResource(context.resources, it) }
    fun drawSticker(c: Canvas, s: Float, bmp: Bitmap, paint: Paint) {
        box.set(-s / 2, -s / 2, s / 2, s / 2)
        c.drawBitmap(bmp, null, box, paint)
    }
    val slots = picks.map { id -> SlotSpec(id, 1) { c, s -> drawSticker(c, s, bitmaps.getValue(id), shadowPaint) } }
    val tokens = picks.map { id -> TokenSpec(id) { c, s -> drawSticker(c, s, bitmaps.getValue(id), bitmapPaint) } }
    return MatchRound(slots, tokens)
}

private fun colors(colorCount: Int, each: Int, rnd: Random): MatchRound {
    val colors = BASKET_COLORS.shuffled(rnd).take(colorCount)
    val slots = colors.map { color -> SlotSpec(color, each) { c, s -> drawBasket(c, s, color) } }
    val tokens = colors.flatMap { color -> List(each) { TokenSpec(color) { c, s -> drawBall(c, s, color) } } }
    return MatchRound(slots, tokens)
}

private fun darker(color: Int) = Color.rgb(
    Color.red(color) * 3 / 4,
    Color.green(color) * 3 / 4,
    Color.blue(color) * 3 / 4,
)

private fun drawBasket(c: Canvas, s: Float, color: Int) {
    stroke.color = darker(color)
    stroke.strokeWidth = s * 0.07f
    box.set(-s * 0.36f, -s * 0.5f, s * 0.36f, s * 0.1f)
    c.drawArc(box, 180f, 180f, false, stroke)
    val body = Path().apply {
        moveTo(-s * 0.48f, -s * 0.12f)
        lineTo(s * 0.48f, -s * 0.12f)
        lineTo(s * 0.36f, s * 0.46f)
        lineTo(-s * 0.36f, s * 0.46f)
        close()
    }
    fill.color = color
    c.drawPath(body, fill)
    stroke.strokeWidth = s * 0.025f
    for (i in 1..3) {
        val y = -s * 0.12f + i * s * 0.145f
        val half = s * (0.48f - 0.12f * (y + s * 0.12f) / (s * 0.58f))
        c.drawLine(-half + s * 0.04f, y, half - s * 0.04f, y, stroke)
    }
    fill.color = darker(color)
    box.set(-s * 0.52f, -s * 0.2f, s * 0.52f, -s * 0.06f)
    c.drawRoundRect(box, s * 0.07f, s * 0.07f, fill)
}

private fun drawBall(c: Canvas, s: Float, color: Int) {
    fill.color = color
    c.drawCircle(0f, 0f, s * 0.42f, fill)
    stroke.color = Color.WHITE
    stroke.strokeWidth = s * 0.05f
    c.drawCircle(0f, 0f, s * 0.42f, stroke)
    fill.color = 0x88FFFFFF.toInt()
    c.drawCircle(-s * 0.14f, -s * 0.15f, s * 0.11f, fill)
}
