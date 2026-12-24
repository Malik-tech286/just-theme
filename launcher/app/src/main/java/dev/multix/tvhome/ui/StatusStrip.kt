package dev.multix.tvhome.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import dev.multix.tvhome.HomeActivity
import dev.multix.tvhome.R
import dev.multix.tvhome.core.Bg
import dev.multix.tvhome.core.Colors
import dev.multix.tvhome.core.NetInfo
import dev.multix.tvhome.core.Prayer
import dev.multix.tvhome.core.Prefs
import dev.multix.tvhome.core.SText
import dev.multix.tvhome.core.Stats
import dev.multix.tvhome.core.W
import dev.multix.tvhome.core.dp
import java.util.Calendar

/**
 * The quiet line under the clock: the next prayer with the time left to it,
 * then a small CPU and memory reading. Both halves have their own switch in
 * settings and the whole line disappears when both are off.
 */
class StatusStrip(private val host: HomeActivity) : LinearLayout(host) {
    private val prayer = SText(host, W.MEDIUM, 13f, Colors.TEXT2)
    private val dot = SText(host, W.REGULAR, 13f, Colors.TEXT4)
    private val stats = SText(host, W.REGULAR, 13f, Colors.TEXT3)
    private val signal = SignalBars(host)
    private val net = SText(host, W.REGULAR, 13f, Colors.TEXT3)

    private val tick = object : Runnable {
        override fun run() {
            render()
            Bg.main.postDelayed(this, 5000)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        dot.text = "  ·  "
        addView(prayer)
        addView(dot)
        addView(stats)
        addView(signal, LinearLayout.LayoutParams(18.dp, 13.dp).apply { marginStart = 8.dp })
        addView(net, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 5.dp })
        setPadding(0, 6.dp, 0, 0)
    }

    fun start() {
        Bg.main.removeCallbacks(tick)
        render()
        Bg.main.postDelayed(tick, 5000)
    }

    fun stop() = Bg.main.removeCallbacks(tick)

    fun render() {
        val showPrayer = Prefs.getB("prayer_on", true)
        val showStats = Prefs.getB("stats_on", true)
        val showNet = Prefs.getB("net_on", true)
        prayer.visibility = if (showPrayer) VISIBLE else GONE
        dot.visibility = if (showPrayer && showStats) VISIBLE else GONE
        stats.visibility = if (showStats) VISIBLE else GONE
        signal.visibility = if (showNet) VISIBLE else GONE
        net.visibility = if (showNet) VISIBLE else GONE
        visibility = if (showPrayer || showStats || showNet) VISIBLE else GONE
        if (showPrayer) {
            val (i, left) = Prayer.next(Calendar.getInstance())
            val name = host.getString(Prayer.NAMES[i])
            val h = left / 3600000L
            val m = (left / 60000L) % 60L
            prayer.text = if (h > 0) host.getString(R.string.prayer_in_hm, name, h, m)
            else host.getString(R.string.prayer_in_m, name, m.coerceAtLeast(1L))
        }
        if (showStats) {
            Bg.load({ Stats.sample(host); Stats.ram to Stats.cpu }) { p ->
                stats.text = host.getString(R.string.stats_fmt, p.first, p.second)
            }
        }
        if (showNet) {
            val link = NetInfo.link(host)
            signal.bars = link.bars
            net.text = host.getString(when (link.transport) {
                NetInfo.WIFI -> R.string.net_wifi
                NetInfo.CABLE -> R.string.net_cable
                NetInfo.MOBILE -> R.string.net_mobile
                else -> R.string.net_none
            })
        }
    }
}

/** Four small bars, filled to the Wi-Fi signal. Drawn, not an image, so it matches the line it sits in. */
class SignalBars(ctx: Context) : View(ctx) {
    var bars = 0
        set(v) {
            field = v.coerceIn(0, 4)
            invalidate()
        }

    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Colors.TEXT2 }
    private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val gap = w * 0.18f
        val bw = (w - gap * 3f) / 4f
        for (i in 0 until 4) {
            val bh = h * (0.34f + 0.22f * i)
            val left = i * (bw + gap)
            val r = bw * 0.3f
            canvas.drawRoundRect(left, h - bh, left + bw, h, r, r, if (i < bars) on else off)
        }
    }
}
