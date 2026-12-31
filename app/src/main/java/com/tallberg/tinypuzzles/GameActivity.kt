package com.tallberg.tinypuzzles

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

/** Full-screen game shell: home button, sounds, and "again / next" buttons shown on completion. */
abstract class GameActivity : ComponentActivity() {

    protected val handler = Handler(Looper.getMainLooper())
    protected lateinit var sounds: Sounds
    private lateinit var doneButtons: LinearLayout
    private lateinit var holdHint: TextView
    private val hideHint = Runnable { holdHint.animate().alpha(0f).withEndAction { holdHint.visibility = View.GONE } }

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

        holdHint = TextView(this).apply {
            text = getString(R.string.hold_to_exit)
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
            background = roundedBackground(0xCC333333.toInt(), dp(20f).toFloat())
            visibility = View.GONE
        }
        root.addView(holdHint, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            setMargins(dp(16f), dp(26f), dp(88f), dp(16f))
        })

        val home = HoldButton(this, R.drawable.ic_home, accent, getString(R.string.home)).apply {
            onHeld = { finish() }
            onTap = { showHoldHint() }
        }
        root.addView(home, FrameLayout.LayoutParams(dp(60f), dp(60f), Gravity.TOP or Gravity.END).apply {
            setMargins(dp(16f), dp(16f), dp(16f), dp(16f))
        })
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = showHoldHint()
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

    /** Parental lock: a tap or the back gesture only explains that the home button must be held. */
    private fun showHoldHint() {
        holdHint.removeCallbacks(hideHint)
        holdHint.animate().cancel()
        holdHint.visibility = View.VISIBLE
        holdHint.alpha = 1f
        holdHint.postDelayed(hideHint, 2500)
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
