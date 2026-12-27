package dev.multix.tvhome.ui

import android.content.Context
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import dev.multix.tvhome.HomeActivity
import dev.multix.tvhome.R
import dev.multix.tvhome.core.Bg
import dev.multix.tvhome.core.Colors
import dev.multix.tvhome.core.Mem
import dev.multix.tvhome.core.NetInfo
import dev.multix.tvhome.core.SText
import dev.multix.tvhome.core.W
import dev.multix.tvhome.core.dp
import dev.multix.tvhome.core.rounded
import java.util.Locale

/**
 * The two buttons under the status line: a speed test that shows download, upload
 * and ping, and a one-tap RAM clean that says how many background apps it asked the
 * system to close. Both are wide
 * pills with big text so they read from a sofa, and both sit on the remote's path.
 */
class HomeActions(private val host: HomeActivity, private val onSpeed: (Double?) -> Unit) : LinearLayout(host) {
    private val speedBtn = BigPill(host, host.getString(R.string.home_speed_btn))
    private val cleanBtn = BigPill(host, host.getString(R.string.home_clean_btn))
    private var speedBusy = false
    private var cleanBusy = false
    private var speedReset: Runnable? = null
    private var cleanReset: Runnable? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(speedBtn)
        addView(cleanBtn, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = 14.dp })
        speedBtn.setOnClickListener { runSpeedTest() }
        cleanBtn.setOnClickListener { cleanRam() }
    }

    /** The pills that can take focus from the remote, in reading order. */
    fun buttons(): List<View> = listOf(speedBtn, cleanBtn).filter { it.visibility == View.VISIBLE }

    private fun resetLater(btn: BigPill, label: Int) {
        val old = if (btn === speedBtn) speedReset else cleanReset
        old?.let { Bg.main.removeCallbacks(it) }
        val r = Runnable { btn.setLabel(host.getString(label)) }
        if (btn === speedBtn) speedReset = r else cleanReset = r
        Bg.main.postDelayed(r, 12_000)
    }

    private fun runSpeedTest() {
        if (speedBusy) return
        speedBusy = true
        speedReset?.let { Bg.main.removeCallbacks(it) }
        speedBtn.setLabel(host.getString(R.string.net_speed_running))
        Bg.loadNet({ NetInfo.quickTest() }) { r ->
            speedBusy = false
            val down = r.down?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
            val up = r.up?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
            val ping = r.pingMs?.toString() ?: "—"
            speedBtn.setLabel(host.getString(R.string.home_speed_result, down, up, ping))
            onSpeed(r.down)
            resetLater(speedBtn, R.string.home_speed_btn)
        }
    }

    private fun cleanRam() {
        if (cleanBusy) return
        cleanBusy = true
        cleanReset?.let { Bg.main.removeCallbacks(it) }
        cleanBtn.setLabel(host.getString(R.string.mem_close_working))
        Bg.load({
            val closed = closeLaunchable(host, setOf(host.packageName))
            Mem.trimCache(host)
            closed
        }) { closed ->
            cleanBusy = false
            cleanBtn.setLabel(if (closed > 0) host.getString(R.string.home_clean_done, closed) else host.getString(R.string.home_clean_none))
            resetLater(cleanBtn, R.string.home_clean_btn)
        }
    }

    /**
     * Asks the system to close the background processes of every app with a launcher icon,
     * except this one. Android gives no way to read another app's memory, so the number of
     * apps asked is the only honest figure this button can report.
     */
    @Suppress("DEPRECATION")
    private fun closeLaunchable(ctx: HomeActivity, keep: Set<String>): Int {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val pm = ctx.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val all = try {
            pm.queryIntentActivities(intent, 0).mapNotNull { it.activityInfo?.packageName }.toSet()
        } catch (e: Exception) {
            emptySet<String>()
        }
        var n = 0
        for (pkg in all) {
            if (pkg == ctx.packageName || pkg in keep) continue
            try {
                am.killBackgroundProcesses(pkg)
                n++
            } catch (e: Exception) {
            }
        }
        return n
    }
}

/** A wide pill with 17sp text: made for a remote and a sofa. */
class BigPill(ctx: Context, text: String) : LinearLayout(ctx) {
    private val tv = SText(ctx, W.MEDIUM, 17f, Colors.WHITE)
    private val idle = rounded(Colors.GLASS_STRONG, 24f.dp)
    private val focused = rounded(0xF2FFFFFF.toInt(), 24f.dp)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(26.dp, 12.dp, 26.dp, 12.dp)
        background = idle
        isFocusable = true
        isClickable = true
        defaultFocusHighlightEnabled = false
        tv.text = text
        tv.maxLines = 1
        addView(tv)
        contentDescription = text
    }

    fun setLabel(text: String) {
        tv.text = text
        contentDescription = text
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        background = if (gainFocus) focused else idle
        tv.setTextColor(if (gainFocus) Colors.INK else Colors.WHITE)
        animate().scaleX(if (gainFocus) 1.06f else 1f).scaleY(if (gainFocus) 1.06f else 1f)
            .setDuration(120).start()
    }
}
