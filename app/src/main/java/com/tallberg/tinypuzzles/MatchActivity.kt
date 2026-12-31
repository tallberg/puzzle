package com.tallberg.tinypuzzles

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View

/** Drag-and-drop matching: shapes onto outlines, pictures onto shadows, balls into baskets. */
class MatchActivity : GameActivity() {

    companion object {
        private const val EXTRA_GAME = "game"
        private const val EXTRA_LEVEL = "level"

        fun intent(context: Context, game: MatchGame, level: Int) =
            Intent(context, MatchActivity::class.java)
                .putExtra(EXTRA_GAME, game.name)
                .putExtra(EXTRA_LEVEL, level)
    }

    private lateinit var board: MatchView
    private lateinit var game: MatchGame
    private var level = 0

    override fun createGameView(): View {
        board = MatchView(this).apply {
            reservedCorner = this@MatchActivity.reservedCorner
            onPicked = { sounds.pick() }
            onMatched = { sounds.snap() }
            onMissed = { sounds.wrong() }
            onCompleted = { showDone() }
        }
        return board
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = runCatching { MatchGame.valueOf(intent.getStringExtra(EXTRA_GAME) ?: "") }.getOrDefault(MatchGame.SHAPES)
        level = intent.getIntExtra(EXTRA_LEVEL, 0).coerceIn(0, game.levels - 1)
        newRound()
    }

    private fun newRound() = board.newRound { rnd -> game.round(this, level, rnd) }

    override fun onReplay() = newRound()

    override fun onNext() {
        if (level < game.levels - 1) level++
        newRound()
    }
}
