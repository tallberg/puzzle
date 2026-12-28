package com.tallberg.tinypuzzles

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import java.util.concurrent.Executors

class PuzzleActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_IMAGE = "image"
        private const val EXTRA_COLS = "cols"
        private const val EXTRA_ROWS = "rows"

        fun intent(context: Context, imageId: String, cols: Int, rows: Int) =
            Intent(context, PuzzleActivity::class.java)
                .putExtra(EXTRA_IMAGE, imageId)
                .putExtra(EXTRA_COLS, cols)
                .putExtra(EXTRA_ROWS, rows)
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var sounds: Sounds
    private lateinit var puzzle: PuzzleView
    private lateinit var doneButtons: LinearLayout
    private var imageId = ""
    private var cols = 2
    private var rows = 2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        goImmersive()
        sounds = Sounds(this)

        imageId = intent.getStringExtra(EXTRA_IMAGE) ?: ""
        cols = intent.getIntExtra(EXTRA_COLS, 2)
        rows = intent.getIntExtra(EXTRA_ROWS, 2)

        val accent = getColor(R.color.accent)
        val root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.bg)) }

        puzzle = PuzzleView(this).apply {
            reservedCorner = dp(80f).toFloat()
            onPiecePicked = { sounds.pick() }
            onPieceSnapped = { sounds.snap() }
            onCompleted = { onPuzzleDone() }
        }
        root.addView(puzzle, FrameLayout.LayoutParams(-1, -1))

        val home = roundButton(R.drawable.ic_home, accent, 60f, getString(R.string.home)).apply {
            setOnClickListener { finish() }
        }
        root.addView(home, FrameLayout.LayoutParams(dp(60f), dp(60f), Gravity.TOP or Gravity.END).apply {
            setMargins(dp(16f), dp(16f), dp(16f), dp(16f))
        })

        doneButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            val size = dp(110f)
            addView(roundButton(R.drawable.ic_replay, getColor(R.color.selected), 110f, getString(R.string.again)).apply {
                setOnClickListener { hideDone(); puzzle.restart() }
            }, LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(32f) })
            addView(roundButton(R.drawable.ic_next, accent, 110f, getString(R.string.next)).apply {
                setOnClickListener { hideDone(); loadNext() }
            }, LinearLayout.LayoutParams(size, size))
        }
        root.addView(doneButtons, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(dp(24f), dp(24f), dp(32f), dp(32f))
        })

        setContentView(root)
        load(imageId)
    }

    private fun load(id: String) {
        imageId = id
        val maxDim = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        executor.execute {
            val image = ImageStore.find(this, id)
            val bmp: Bitmap? = image?.let { ImageStore.load(this, it, maxDim) }
            handler.post {
                if (isFinishing || isDestroyed) return@post
                if (bmp == null) finish() else puzzle.setPuzzle(bmp, cols, rows)
            }
        }
    }

    private fun loadNext() {
        val all = ImageStore.all(this)
        if (all.isEmpty()) return finish()
        val i = all.indexOfFirst { it.id == imageId }
        load(all[(i + 1).mod(all.size)].id)
    }

    private fun onPuzzleDone() {
        sounds.win()
        handler.postDelayed({
            doneButtons.visibility = View.VISIBLE
            doneButtons.scaleX = 0f
            doneButtons.scaleY = 0f
            doneButtons.animate().scaleX(1f).scaleY(1f).setDuration(400)
                .setInterpolator(OvershootInterpolator()).start()
        }, 1200)
    }

    private fun hideDone() {
        handler.removeCallbacksAndMessages(null)
        doneButtons.visibility = View.GONE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        sounds.release()
    }
}
