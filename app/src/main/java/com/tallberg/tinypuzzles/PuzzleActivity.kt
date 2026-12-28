package com.tallberg.tinypuzzles

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import java.util.concurrent.Executors

class PuzzleActivity : GameActivity() {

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
    private lateinit var puzzle: PuzzleView
    private var imageId = ""

    override fun createGameView(): View {
        puzzle = PuzzleView(this).apply {
            reservedCorner = this@PuzzleActivity.reservedCorner
            onPiecePicked = { sounds.pick() }
            onPieceSnapped = { sounds.snap() }
            onCompleted = { showDone() }
        }
        return puzzle
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        load(intent.getStringExtra(EXTRA_IMAGE) ?: "")
    }

    override fun onReplay() = puzzle.restart()

    override fun onNext() {
        val all = ImageStore.all(this)
        if (all.isEmpty()) return finish()
        val i = all.indexOfFirst { it.id == imageId }
        load(all[(i + 1).mod(all.size)].id)
    }

    private fun load(id: String) {
        imageId = id
        val cols = intent.getIntExtra(EXTRA_COLS, 2)
        val rows = intent.getIntExtra(EXTRA_ROWS, 2)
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

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }
}
