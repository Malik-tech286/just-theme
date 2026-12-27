package dev.multix.tvhome.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.net.ConnectivityManager
import android.net.Network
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
 *
 * The speed figure never leaves a hole: before the first reading it shows a dash,
 * while a reading is running it says so, and an old reading carries its age.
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
    private var online = true
    private var netCallback: ConnectivityManager.NetworkCallback? = null

    // The last text each label was given: setText costs a measure and a layout,
    // so it only happens when the words actually changed.
    private var lastPrayer = ""
    private var lastStats = ""
    private var lastNet = ""
    private var lastSpeed = ""
    private var prayerMinute = -1L
    private var prayerText = ""
    private var netBusy = false

    private val tick = object : Runnable {
        override fun run() {
            render()
            Bg.main.postDelayed(this, 10_000)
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
        watchNetwork()
        render()
        Bg.main.postDelayed(tick, 10_000)
        Bg.main.postDelayed(probeTick, 1500)
    }

    fun stop() {
        Bg.main.removeCallbacks(tick)
        Bg.main.removeCallbacks(probeTick)
        val cb = netCallback ?: return
        netCallback = null
        try {
            (host.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.unregisterNetworkCallback(cb)
        } catch (e: Exception) {
            Bg.warn("could not stop watching the network: ${e.javaClass.simpleName}")
        }
    }

    /**
     * A reading is taken again as soon as the box is back on a network, instead of
     * waiting for the next scheduled one.
     */
    private fun watchNetwork() {
        if (netCallback != null) return
        val cm = host.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Bg.main.post {
                    // Only a real return counts: the first callback at start is the network we already had.
                    if (!online) {
                        Prefs.putS("speed_at", "0")
                        Prefs.putI("speed_fail", 0)
                    }
                    online = true
                    maybeProbe()
                    render()
                }
            }

            override fun onLost(network: Network) {
                Bg.main.post {
                    online = false
                    render()
                }
            }
        }
        try {
            cm.registerDefaultNetworkCallback(cb)
            netCallback = cb
        } catch (e: Exception) {
            Bg.warn("could not watch the network: ${e.javaClass.simpleName}")
        }
    }

    /**
     * The figure on the line keeps itself fresh: a quarter-megabyte download while the
     * box is on Wi-Fi or a cable. A success waits twenty minutes; a failure is retried
     * after a minute, then after five, then back to twenty, so a bad moment at boot does
     * not leave the line empty for long. A stored time in the future counts as stale,
     * because the clock can jump backwards. On mobile data nothing is spent on its own.
     */
    private fun maybeProbe() {
        if (probing) return
        // The connection reading is a system call, so it stays off the UI thread.
        Bg.loadNet({ NetInfo.link(host) }) { link ->
            online = link.online
            if (link.online && link.transport != NetInfo.MOBILE) startProbe()
        }
    }

    private fun startProbe() {
        val last = Prefs.getS("speed_at", "").toLongOrNull() ?: 0L
        val fails = Prefs.getI("speed_fail", 0)
        val gap = when {
            fails <= 0 -> 20 * 60_000L
            fails == 1 -> 60_000L
            fails == 2 -> 5 * 60_000L
            else -> 20 * 60_000L
        }
        val since = System.currentTimeMillis() - last
        if (since in 0 until gap) return
        probing = true
        render()
        Bg.loadNet({ NetInfo.probe() }) { v ->
            probing = false
            val now = System.currentTimeMillis()
            if (v != null) {
                Prefs.putS("speed_mbps", String.format(Locale.US, "%.1f", v))
                Prefs.putS("speed_when", now.toString())
                Prefs.putI("speed_fail", 0)
            } else {
                Prefs.putI("speed_fail", fails + 1)
            }
            Prefs.putS("speed_at", now.toString())
            render()
        }
    }

    /** Called by the speed test button once it has a fresh figure. */
    fun showSpeed(mbps: Double?) {
        if (mbps != null) {
            Prefs.putS("speed_mbps", String.format(Locale.US, "%.1f", mbps))
            Prefs.putS("speed_when", System.currentTimeMillis().toString())
            Prefs.putI("speed_fail", 0)
        }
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
            // The next prayer only moves once a minute, so it is worked out once a minute.
            val now = Calendar.getInstance()
            val minute = now.get(Calendar.HOUR_OF_DAY) * 60L + now.get(Calendar.MINUTE)
            if (minute != prayerMinute) {
                prayerMinute = minute
                val (i, left) = Prayer.next(now)
                val name = host.getString(Prayer.NAMES[i])
                val h = left / 3600000L
                val m = (left / 60000L) % 60L
                prayerText = if (h > 0) host.getString(R.string.prayer_in_hm, name, h, m)
                else host.getString(R.string.prayer_in_m, name, m.coerceAtLeast(1L))
            }
            lastPrayer = show(prayer, prayerText, lastPrayer)
        }
        if (showStats) {
            Bg.load({ Stats.sample(host); Stats.ram to Stats.cpu }) { p ->
                lastStats = show(stats, host.getString(R.string.stats_fmt, p.first, p.second), lastStats)
            }
        }
        speed.visibility = if (showNet) VISIBLE else GONE
        netDot.visibility = speed.visibility
        if (showNet) readLink()
        row.visibility = if (showPrayer || showStats || showNet) VISIBLE else GONE
    }

    /** Sets [text] on [tv] only when it differs from [last], and returns the new last value. */
    private fun show(tv: android.widget.TextView, text: String, last: String): String {
        if (text != last) tv.text = text
        return text
    }

    /** The connection and the speed figure, read off the UI thread. */
    private fun readLink() {
        if (netBusy) return
        netBusy = true
        Bg.load({ NetInfo.link(host) }) { link ->
            netBusy = false
            online = link.online
            signal.bars = link.bars
            val transport = host.getString(when (link.transport) {
                NetInfo.WIFI -> R.string.net_wifi
                NetInfo.CABLE -> R.string.net_cable
                NetInfo.MOBILE -> R.string.net_mobile
                else -> R.string.net_none
            })
            lastNet = show(net, transport, lastNet)
            lastSpeed = show(speed, speedText(), lastSpeed)
        }
    }

    private fun speedText(): String {
        val mbps = Prefs.getS("speed_mbps", "")
        val when_ = Prefs.getS("speed_when", "").toLongOrNull() ?: 0L
        return when {
            mbps.isNotEmpty() -> {
                val age = if (when_ > 0) System.currentTimeMillis() - when_ else 0L
                if (age > 60 * 60_000L) host.getString(R.string.net_speed_age, mbps, ageText(age))
                else host.getString(R.string.net_speed_line, mbps)
            }
            probing -> host.getString(R.string.net_speed_wait)
            else -> host.getString(R.string.net_speed_blank)
        }
    }

    /** "2 س" or "3 ي" — short enough for the line. */
    private fun ageText(ms: Long): String {
        val hours = ms / 3_600_000L
        return if (hours < 24) host.getString(R.string.net_age_h, hours.coerceAtLeast(1L))
        else host.getString(R.string.net_age_d, (hours / 24).coerceAtLeast(1L))
    }
}

/** Four small bars, filled to the Wi-Fi signal. Drawn, not an image, so it matches the line it sits in. */
class SignalBars(ctx: Context) : View(ctx) {
    var bars = 0
        set(v) {
            val n = v.coerceIn(0, 4)
            // A redraw for the same four bars is wasted work on the render thread.
            if (n == field) return
            field = n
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
