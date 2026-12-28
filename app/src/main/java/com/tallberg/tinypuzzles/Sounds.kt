package com.tallberg.tinypuzzles

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

class Sounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val pick = pool.load(context, R.raw.pick, 1)
    private val snap = pool.load(context, R.raw.snap, 1)
    private val win = pool.load(context, R.raw.win, 1)
    private val wrong = pool.load(context, R.raw.wrong, 1)

    fun pick() = play(pick, 0.6f)
    fun snap() = play(snap, 1f)
    fun win() = play(win, 1f)
    fun wrong() = play(wrong, 0.5f)

    private fun play(id: Int, volume: Float) {
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    fun release() = pool.release()
}
