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
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    /** Grid sizes offered, from easiest to hardest (cols x rows). */
    private val levels = listOf(2 to 1, 2 to 2, 3 to 2, 3 to 3)

    private val executor = Executors.newFixedThreadPool(2)
    private val handler = Handler(Looper.getMainLooper())
    private val thumbs = LruCache<String, Bitmap>(64)
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val levelViews = mutableListOf<LevelChip>()
    private lateinit var adapter: ImageAdapter
    private val matchAdapters = MatchGame.entries.associateWith { MatchLevelAdapter(it) }
    private lateinit var grid: RecyclerView
    private lateinit var puzzleTab: ModeTab
    private val matchTabs = mutableMapOf<MatchGame, ModeTab>()

    /** Selected drag-and-drop game, or null for the jigsaw puzzle. */
    private var matchGame: MatchGame?
        get() = MatchGame.entries.firstOrNull { it.name == prefs.getString("mode", null) }
        set(v) {
            prefs.edit().putString("mode", v?.name).apply()
        }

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
        val widthDp = resources.configuration.screenWidthDp
        val compactTabs = widthDp < 1100
        puzzleTab = ModeTab(this, R.drawable.ic_puzzle, getString(R.string.mode_puzzle), compactTabs).apply {
            setOnClickListener { matchGame = null; updateMode() }
        }
        header.addView(puzzleTab, LinearLayout.LayoutParams(-2, dp(60f)))
        MatchGame.entries.forEach { game ->
            val tab = ModeTab(this, game.icon, getString(game.label), compactTabs).apply {
                setOnClickListener { matchGame = game; updateMode() }
            }
            matchTabs[game] = tab
            header.addView(tab, LinearLayout.LayoutParams(-2, dp(60f)).apply { marginStart = dp(10f) })
        }
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val chipWidth = if (widthDp < 720) 60f else 76f

        levels.forEachIndexed { i, (c, r) ->
            val chip = LevelChip(this, c, r).apply {
                contentDescription = getString(R.string.pieces_count, c * r)
                setOnClickListener {
                    level = i
                    updateLevels()
                }
            }
            levelViews += chip
            header.addView(chip, LinearLayout.LayoutParams(dp(chipWidth), dp(60f)).apply { marginStart = dp(10f) })
        }
        root.addView(header)
        updateLevels()

        val span = max(2, (resources.configuration.screenWidthDp - 40) / 190)
        adapter = ImageAdapter()
        grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, span)
            clipToPadding = false
            setPadding(0, dp(12f), 0, dp(24f))
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateMode()

        // Parental lock: back must not drop a toddler out of the app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
    }

    private fun updateMode() {
        val game = matchGame
        puzzleTab.isSelected = game == null
        matchTabs.forEach { (g, tab) -> tab.isSelected = g == game }
        levelViews.forEach { it.visibility = if (game != null) View.GONE else View.VISIBLE }
        grid.adapter = if (game != null) matchAdapters.getValue(game) else adapter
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

    private inner class MatchLevelAdapter(private val game: MatchGame) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemCount() = game.levels

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val card = AspectCard(this@MainActivity).apply {
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply {
                    val m = dp(8f)
                    setMargins(m, m, m, m)
                }
                background = roundedBackground(Color.WHITE, dp(18f).toFloat())
                elevation = dp(3f).toFloat()
                isClickable = true
                isFocusable = true
                foreground = getDrawable(android.R.drawable.list_selector_background)
            }
            return object : RecyclerView.ViewHolder(card) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val card = holder.itemView as AspectCard
            card.removeAllViews()
            card.addView(MatchPreview(this@MainActivity, game.round(this@MainActivity, position, Random(position))), FrameLayout.LayoutParams(-1, -1))
            card.contentDescription = getString(R.string.level_n, position + 1)
            card.setOnClickListener { startActivity(MatchActivity.intent(this@MainActivity, game, position)) }
        }
    }
}

/** Shows the items of a level so it can be recognised without reading. */
class MatchPreview(context: Context, round: MatchRound) : View(context) {
    private val tokens = round.tokens.sortedBy { it.key.hashCode() }

    override fun onDraw(canvas: Canvas) {
        val count = tokens.size
        val cols = if (count <= 3) count else (count + 1) / 2
        val rows = if (count <= 3) 1 else 2
        val cell = min(width / (cols + 0.5f), height / (rows + 0.5f))
        val size = cell * 0.85f
        val top = (height - rows * cell) / 2
        tokens.forEachIndexed { i, token ->
            val row = i / cols
            val inRow = if (row == rows - 1) count - row * cols else cols
            val left = (width - inRow * cell) / 2
            canvas.save()
            canvas.translate(left + cell * (i % cols + 0.5f), top + cell * (row + 0.5f))
            token.draw(canvas, size)
            canvas.restore()
        }
    }
}

/** Big pill button for switching between games. */
class ModeTab(context: Context, icon: Int, label: String, compact: Boolean) : LinearLayout(context) {
    private val iconView = ImageView(context).apply { setImageResource(icon) }
    private val text = TextView(context).apply {
        this.text = label
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val p = context.dp(16f)
        setPadding(p, 0, if (compact) p - context.dp(8f) else p + context.dp(4f), 0)
        elevation = context.dp(3f).toFloat()
        isClickable = true
        isFocusable = true
        addView(iconView, LayoutParams(context.dp(36f), context.dp(36f)).apply { marginEnd = context.dp(8f) })
        if (!compact) addView(text)
        contentDescription = label
        refresh()
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        refresh()
    }

    private fun refresh() {
        val fg = if (isSelected) Color.WHITE else context.getColor(R.color.accent)
        val bg = if (isSelected) context.getColor(R.color.selected) else Color.WHITE
        background = roundedBackground(bg, context.dp(30f).toFloat())
        iconView.setColorFilter(fg)
        text.setTextColor(if (isSelected) Color.WHITE else context.getColor(R.color.text))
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
