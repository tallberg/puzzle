package com.tallberg.tinypuzzles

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

/** Full-screen game shell: home button, sounds, and "again / next" buttons shown on completion. */
abstract class GameActivity : ComponentActivity() {

    protected val handler = Handler(Looper.getMainLooper())
    protected lateinit var sounds: Sounds
    private lateinit var doneButtons: LinearLayout

    /** Space in the top-right corner covered by the home button. */
    protected val reservedCorner: Float get() = dp(80f).toFloat()

    protected abstract fun createGameView(): View
    protected abstract fun onReplay()
    protected abstract fun onNext()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        goImmersive()
        sounds = Sounds(this)

        val accent = getColor(R.color.accent)
        val root = FrameLayout(this).apply { setBackgroundColor(getColor(R.color.bg)) }
        root.addView(createGameView(), FrameLayout.LayoutParams(-1, -1))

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
                setOnClickListener { hideDone(); onReplay() }
            }, LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(32f) })
            addView(roundButton(R.drawable.ic_next, accent, 110f, getString(R.string.next)).apply {
                setOnClickListener { hideDone(); onNext() }
            }, LinearLayout.LayoutParams(size, size))
        }
        root.addView(doneButtons, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(dp(24f), dp(24f), dp(32f), dp(32f))
        })

        setContentView(root)
    }

    protected fun showDone() {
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
        sounds.release()
    }
}
