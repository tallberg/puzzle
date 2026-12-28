package com.tallberg.tinypuzzles

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View

/** Drag each coloured shape onto its matching outline. */
class ShapesActivity : GameActivity() {

    companion object {
        private const val EXTRA_COUNT = "count"
        const val MAX_COUNT = 5

        fun intent(context: Context, count: Int) =
            Intent(context, ShapesActivity::class.java).putExtra(EXTRA_COUNT, count)
    }

    private lateinit var shapes: ShapesView
    private var count = 3

    override fun createGameView(): View {
        shapes = ShapesView(this).apply {
            reservedCorner = this@ShapesActivity.reservedCorner
            onPicked = { sounds.pick() }
            onMatched = { sounds.snap() }
            onMissed = { sounds.wrong() }
            onCompleted = { showDone() }
        }
        return shapes
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        count = intent.getIntExtra(EXTRA_COUNT, 3).coerceIn(2, MAX_COUNT)
        shapes.newRound(count)
    }

    override fun onReplay() = shapes.newRound(count)

    override fun onNext() {
        if (count < MAX_COUNT) count++
        shapes.newRound(count)
    }
}
