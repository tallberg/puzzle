package com.tallberg.tinypuzzles

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

class MainActivity : ComponentActivity() {

    /** Grid sizes offered, from easiest to hardest (cols x rows). */
    private val levels = listOf(2 to 1, 2 to 2, 3 to 2, 3 to 3)

    private val executor = Executors.newFixedThreadPool(2)
    private val handler = Handler(Looper.getMainLooper())
    private val thumbs = LruCache<String, Bitmap>(64)
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val levelViews = mutableListOf<LevelChip>()
    private lateinit var adapter: ImageAdapter

    private var level: Int
        get() = prefs.getInt("level", 1).coerceIn(0, levels.lastIndex)
        set(v) {
            prefs.edit().putInt("level", v).apply()
        }

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        executor.execute {
            val imported = ImageStore.import(this, uri)
            handler.post {
                if (imported == null) {
                    Toast.makeText(this, R.string.import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    refresh()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        goImmersive()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(16f), dp(20f), 0)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(getColor(R.color.text))
        }, LinearLayout.LayoutParams(0, -2, 1f))

        levels.forEachIndexed { i, (c, r) ->
            val chip = LevelChip(this, c, r).apply {
                contentDescription = getString(R.string.pieces_count, c * r)
                setOnClickListener {
                    level = i
                    updateLevels()
                }
            }
            levelViews += chip
            header.addView(chip, LinearLayout.LayoutParams(dp(76f), dp(60f)).apply { marginStart = dp(10f) })
        }
        root.addView(header)
        updateLevels()

        val span = max(2, (resources.configuration.screenWidthDp - 40) / 190)
        adapter = ImageAdapter()
        val grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, span)
            adapter = this@MainActivity.adapter
            clipToPadding = false
            setPadding(0, dp(12f), 0, dp(24f))
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }

    private fun refresh() {
        adapter.images = ImageStore.all(this)
        adapter.notifyDataSetChanged()
    }

    private fun updateLevels() {
        levelViews.forEachIndexed { i, v -> v.isSelected = i == level; v.invalidate() }
    }

    private fun startPuzzle(image: PuzzleImage) {
        val (c, r) = levels[level]
        startActivity(PuzzleActivity.intent(this, image.id, c, r))
    }

    private fun confirmRemove(image: PuzzleImage) {
        AlertDialog.Builder(this)
            .setTitle(R.string.remove_photo_title)
            .setPositiveButton(R.string.remove) { _, _ ->
                ImageStore.delete(image)
                thumbs.remove(image.id)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private class Holder(val card: AspectCard, val image: ImageView) : RecyclerView.ViewHolder(card)

    private inner class ImageAdapter : RecyclerView.Adapter<Holder>() {
        var images: List<PuzzleImage> = emptyList()

        override fun getItemCount() = images.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val card = AspectCard(this@MainActivity).apply {
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply {
                    val m = dp(8f)
                    setMargins(m, m, m, m)
                }
                clipToOutline = true
                elevation = dp(3f).toFloat()
                isClickable = true
                isFocusable = true
                foreground = getDrawable(android.R.drawable.list_selector_background)
            }
            val image = ImageView(this@MainActivity)
            card.addView(image, FrameLayout.LayoutParams(-1, -1))
            return Holder(card, image)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val radius = dp(18f).toFloat()
            if (position == 0) {
                holder.card.background = roundedBackground(getColor(R.color.accent), radius)
                holder.image.tag = null
                holder.image.scaleType = ImageView.ScaleType.CENTER_INSIDE
                holder.image.setImageResource(R.drawable.ic_add_big)
                holder.card.contentDescription = getString(R.string.add_photo)
                holder.card.setOnClickListener {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                holder.card.setOnLongClickListener(null)
                return
            }
            val item = images[position - 1]
            holder.card.background = roundedBackground(Color.WHITE, radius)
            holder.card.contentDescription = null
            holder.image.scaleType = ImageView.ScaleType.CENTER_CROP
            holder.image.tag = item.id
            holder.card.setOnClickListener { startPuzzle(item) }
            if (item.isUserImage) {
                holder.card.setOnLongClickListener { confirmRemove(item); true }
            } else {
                holder.card.setOnLongClickListener(null)
            }

            val cached = thumbs.get(item.id)
            if (cached != null) {
                holder.image.setImageBitmap(cached)
            } else {
                holder.image.setImageDrawable(null)
                executor.execute {
                    val bmp = ImageStore.load(this@MainActivity, item, 400) ?: return@execute
                    handler.post {
                        thumbs.put(item.id, bmp)
                        if (holder.image.tag == item.id) holder.image.setImageBitmap(bmp)
                    }
                }
            }
        }
    }
}

/** Card that keeps a 4:3 shape. */
class AspectCard(context: Context) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = w * 3 / 4
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
        )
    }
}

/** Difficulty picker drawn as a little grid, so non-readers can choose by sight. */
class LevelChip(context: Context, private val cols: Int, private val rows: Int) : View(context) {
    private val density = resources.displayMetrics.density
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cell = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        isClickable = true
        isFocusable = true
        elevation = 3 * density
    }

    override fun onDraw(canvas: Canvas) {
        val r = 14 * density
        bg.color = if (isSelected) context.getColor(R.color.selected) else Color.WHITE
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, r, r, bg)

        cell.color = if (isSelected) Color.WHITE else context.getColor(R.color.accent)
        val pad = 10 * density
        val gap = 3 * density
        val availW = width - 2 * pad
        val availH = height - 2 * pad
        val size = min((availW - gap * (cols - 1)) / cols, (availH - gap * (rows - 1)) / rows)
        val gridW = size * cols + gap * (cols - 1)
        val gridH = size * rows + gap * (rows - 1)
        val left = (width - gridW) / 2
        val top = (height - gridH) / 2
        for (y in 0 until rows) for (x in 0 until cols) {
            val l = left + x * (size + gap)
            val t = top + y * (size + gap)
            rect.set(l, t, l + size, t + size)
            canvas.drawRoundRect(rect, 3 * density, 3 * density, cell)
        }
    }
}
