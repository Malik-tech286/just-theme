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
import java.util.Locale

/**
 * The quiet block under the clock: the next prayer with the time left to it,
 * then a small CPU and memory reading, the connection, the measured speed, and
 * under them the two buttons that live on the home screen (speed test and RAM
 * clean). The line has its own switch in settings; the buttons are always there.
 */
class StatusStrip(private val host: HomeActivity) : LinearLayout(host) {
    private val row = LinearLayout(host)
    private val prayer = SText(host, W.MEDIUM, 13f, Colors.TEXT2)
    private val dot = SText(host, W.REGULAR, 13f, Colors.TEXT4)
    private val stats = SText(host, W.REGULAR, 13f, Colors.TEXT3)
    private val signal = SignalBars(host)
    private val net = SText(host, W.REGULAR, 13f, Colors.TEXT3)
    private val netDot = SText(host, W.REGULAR, 13f, Colors.TEXT4)
    private val speed = SText(host, W.REGULAR, 13f, Colors.TEXT3)
    val actions = HomeActions(host) { showSpeed(it) }

    private var probing = false

    private val tick = object : Runnable {
        override fun run() {
            render()
            Bg.main.postDelayed(this, 5000)
        }
    }

    private val probeTick = object : Runnable {
        override fun run() {
            maybeProbe()
            Bg.main.postDelayed(this, 60_000)
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.START
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        dot.text = "  ·  "
        netDot.text = "  ·  "
        row.addView(prayer)
        row.addView(dot)
        row.addView(stats)
        row.addView(signal, LinearLayout.LayoutParams(18.dp, 13.dp).apply { marginStart = 8.dp })
        row.addView(net, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 5.dp })
        row.addView(netDot)
        row.addView(speed)
        addView(row)
        addView(actions, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12.dp })
        setPadding(0, 6.dp, 0, 0)
    }

    fun start() {
        Bg.main.removeCallbacks(tick)
        Bg.main.removeCallbacks(probeTick)
        render()
        Bg.main.postDelayed(tick, 5000)
        Bg.main.postDelayed(probeTick, 1500)
    }

    fun stop() {
        Bg.main.removeCallbacks(tick)
        Bg.main.removeCallbacks(probeTick)
    }

    /**
     * The figure on the line keeps itself fresh: a quarter-megabyte download every
     * twenty minutes while the box is on Wi-Fi or a cable. On mobile data it stays
     * with whatever was measured last, so it never spends his allowance on its own.
     */
    private fun maybeProbe() {
        if (probing) return
        val link = NetInfo.link(host)
        if (!link.online || link.transport == NetInfo.MOBILE) return
        val last = Prefs.getS("speed_at", "").toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - last < 20 * 60_000L) return
        probing = true
        Bg.load({ NetInfo.probe() }) { v ->
            probing = false
            if (v != null) {
                Prefs.putS("speed_mbps", String.format(Locale.US, "%.1f", v))
                render()
            }
            Prefs.putS("speed_at", System.currentTimeMillis().toString())
        }
    }

    /** Called by the speed test button once it has a fresh figure. */
    fun showSpeed(mbps: Double?) {
        if (mbps != null) Prefs.putS("speed_mbps", String.format(Locale.US, "%.1f", mbps))
        render()
    }

    fun render() {
        val showPrayer = Prefs.getB("prayer_on", true)
        val showStats = Prefs.getB("stats_on", true)
        val showNet = Prefs.getB("net_on", true)
        prayer.visibility = if (showPrayer) VISIBLE else GONE
        dot.visibility = if (showPrayer && showStats) VISIBLE else GONE
        stats.visibility = if (showStats) VISIBLE else GONE
        signal.visibility = if (showNet) VISIBLE else GONE
        net.visibility = if (showNet) VISIBLE else GONE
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
        var mbps = ""
        if (showNet) {
            val link = NetInfo.link(host)
            signal.bars = link.bars
            net.text = host.getString(when (link.transport) {
                NetInfo.WIFI -> R.string.net_wifi
                NetInfo.CABLE -> R.string.net_cable
                NetInfo.MOBILE -> R.string.net_mobile
                else -> R.string.net_none
            })
            mbps = Prefs.getS("speed_mbps", "")
        }
        speed.visibility = if (showNet && mbps.isNotEmpty()) VISIBLE else GONE
        netDot.visibility = speed.visibility
        if (speed.visibility == VISIBLE) speed.text = host.getString(R.string.net_speed_line, mbps)
        row.visibility = if (showPrayer || showStats || showNet) VISIBLE else GONE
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
