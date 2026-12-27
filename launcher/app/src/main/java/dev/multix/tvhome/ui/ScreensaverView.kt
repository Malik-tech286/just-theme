package dev.multix.tvhome.ui

import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.multix.tvhome.HomeActivity
import dev.multix.tvhome.R
import dev.multix.tvhome.core.Bg
import dev.multix.tvhome.core.Colors
import dev.multix.tvhome.core.Motion
import dev.multix.tvhome.core.Prayer
import dev.multix.tvhome.core.SText
import dev.multix.tvhome.core.W
import dev.multix.tvhome.core.dp
import dev.multix.tvhome.core.frame
import dev.multix.tvhome.core.margins
import java.util.Calendar

/**
 * What the box shows when the remote has been still for five minutes: the big
 * clock, the next prayer with its countdown and the weather, on pure black so
 * the panel is not lit up for nothing. Any key goes back to the home screen,
 * and it only ever appears while the home screen itself is in front.
 */
class ScreensaverView(private val home: HomeActivity) : OverlayView(home) {
    private val clock = ClockView(home)
    private val prayer = SText(home, W.MEDIUM, 26f, Colors.TEXT2)
    private val hint = SText(home, W.REGULAR, 14f, Colors.TEXT4)

    private var lastPrayer = ""
    private var lastExtra = ""

    private val tick = object : Runnable {
        override fun run() {
            render()
            // Once a minute, timed to land just after the minute turns, so the
            // countdown is never a stale minute and the panel wakes 60 times an
            // hour instead of 720.
            val now = Calendar.getInstance()
            val left = 60_000L - (now.get(Calendar.SECOND) * 1000L + now.get(Calendar.MILLISECOND))
            Bg.main.postDelayed(this, left.coerceAtLeast(250L))
        }
    }

    init {
        setBackgroundColor(0xFF000000.toInt())
        val column = LinearLayout(home).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        column.addView(clock, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        prayer.gravity = Gravity.CENTER
        prayer.setPadding(0, 18.dp, 0, 0)
        column.addView(prayer, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(column, frame(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        hint.text = home.getString(R.string.saver_hint)
        hint.gravity = Gravity.CENTER
        addView(hint, frame(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).margins(bottom = 44.dp))
    }

    fun open() {
        isOpen = true
        visibility = VISIBLE
        alpha = 0f
        home.pauseWallpaper(true)
        render()
        clock.start()
        Bg.main.removeCallbacks(tick)
        tick.run()
        animate().alpha(1f).setDuration(600).setInterpolator(Motion.out).start()
    }

    private fun render() {
        val (i, left) = Prayer.next(Calendar.getInstance())
        val name = home.getString(Prayer.NAMES[i])
        val h = left / 3600000L
        val m = (left / 60000L) % 60L
        val text = if (h > 0) home.getString(R.string.prayer_in_hm, name, h, m)
        else home.getString(R.string.prayer_in_m, name, m.coerceAtLeast(1L))
        // A setText costs a measure and a layout; the words change once a minute at most.
        if (text != lastPrayer) {
            lastPrayer = text
            prayer.text = text
        }
        val extra = home.weatherLine()
        if (extra != lastExtra) {
            lastExtra = extra
            clock.extra = extra
        }
    }

    /** Any key at all goes back: there is nothing to navigate on this screen. */
    override fun onKey(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) dismiss()
        return true
    }

    override fun dismiss(animate: Boolean) {
        if (!isOpen) return
        isOpen = false
        Bg.main.removeCallbacks(tick)
        clock.stop()
        home.pauseWallpaper(false)
        val done = Runnable { visibility = GONE }
        if (!animate) done.run() else animate().alpha(0f).setDuration(280).setInterpolator(Motion.accel)
            .withEndAction(done).start()
        home.overlayClosed(this)
    }
}
