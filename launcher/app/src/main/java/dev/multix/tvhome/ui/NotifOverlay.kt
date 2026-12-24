package dev.multix.tvhome.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import dev.multix.tvhome.HomeActivity
import dev.multix.tvhome.R
import dev.multix.tvhome.core.Bg
import dev.multix.tvhome.core.Colors
import dev.multix.tvhome.core.Lang
import dev.multix.tvhome.core.Motion
import dev.multix.tvhome.core.Notifs
import dev.multix.tvhome.core.SText
import dev.multix.tvhome.core.W
import dev.multix.tvhome.core.dp
import dev.multix.tvhome.core.frame
import dev.multix.tvhome.core.margins
import dev.multix.tvhome.core.roundClip
import dev.multix.tvhome.core.rounded
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One notification: the app's icon, what it says and when it arrived. */
class NotifRow(ctx: Context) : FrameLayout(ctx), Selectable {
    override val view: View get() = this
    private val plate = View(ctx)
    private val icon = ImageView(ctx)
    private val title = SText(ctx, W.MEDIUM, 15f, Colors.WHITE)
    private val body = SText(ctx, W.REGULAR, 13f, Colors.TEXT3)
    private val when_ = SText(ctx, W.REGULAR, 12f, Colors.TEXT4)
    var onClick: (() -> Unit)? = null
    private var t = 0f

    init {
        plate.background = rounded(0xF2FFFFFF.toInt(), 12f.dp)
        plate.alpha = 0f
        addView(plate, frame(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        icon.setImageResource(R.drawable.ic_bell)
        icon.setColorFilter(Colors.WHITE)
        icon.roundClip(8f.dp)
        addView(icon, frame(30.dp, 30.dp, Gravity.START or Gravity.CENTER_VERTICAL).margins(start = 14.dp))
        title.maxLines = 1
        title.ellipsize = TextUtils.TruncateAt.END
        body.maxLines = 2
        body.ellipsize = TextUtils.TruncateAt.END
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(title)
        col.addView(body)
        addView(col, frame(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL)
            .margins(start = 56.dp, end = 92.dp))
        when_.textAlignment = View.TEXT_ALIGNMENT_VIEW_END
        addView(when_, frame(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL).margins(end = 14.dp))
    }

    fun setIcon(d: Drawable?) {
        if (d == null) {
            icon.setImageResource(R.drawable.ic_bell)
            icon.setColorFilter(Colors.WHITE)
        } else {
            icon.clearColorFilter()
            icon.setImageDrawable(d)
        }
    }

    fun setTitle(s: String) { title.text = s }

    fun setBody(s: String) { body.text = s; body.visibility = if (s.isEmpty()) GONE else VISIBLE }

    fun setWhen(s: String) { when_.text = s }

    override fun select(on: Boolean, animate: Boolean) {
        val d = if (animate) Motion.MED else 0L
        t = if (on) 1f else 0f
        plate.animate().alpha(if (on) 1f else 0f).setDuration(d).start()
        val ink = if (on) Colors.INK else Colors.WHITE
        val ink2 = if (on) Colors.INK2 else Colors.TEXT3
        title.setTextColor(ink)
        body.setTextColor(ink2)
        when_.setTextColor(if (on) Colors.INK2 else Colors.TEXT4)
        animate().scaleX(if (on) 1.01f else 1f).scaleY(if (on) 1.01f else 1f).setDuration(d)
            .setInterpolator(Motion.out).start()
    }

    override fun click() { onClick?.invoke() }
}

/**
 * What is on the notification shade right now, in one list. Without the
 * notification access grant the panel says so and offers the switch instead of
 * showing an empty screen.
 */
class NotifOverlay(host: HomeActivity) : OverlayView(host) {
    private val title = SText(host, W.MEDIUM, 26f, Colors.WHITE)
    private val hint = SText(host, W.REGULAR, 14f, Colors.TEXT3)
    private val empty = SText(host, W.REGULAR, 15f, Colors.TEXT3)
    private val clip = FrameLayout(host)
    private val list = LinearLayout(host)
    private val rows = ArrayList<NotifRow>()
    private val granted = ArrayList<ListRow>()
    private var index = 0
    private var scroll = 0f
    private var holder: Bitmap? = null

    private val format = SimpleDateFormat("HH:mm", Locale.US)
    private val updater: () -> Unit = { sync() }

    init {
        setBackgroundColor(0xF20B0C0F.toInt())
        val head = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
        head.addView(title, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        head.addView(hint)
        addView(head, frame(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP)
            .margins(start = 58.dp, top = 40.dp, end = 58.dp))
        list.orientation = LinearLayout.VERTICAL
        list.clipChildren = false
        list.setPadding(0, 0, 0, 18.dp)
        clip.clipChildren = true
        clip.addView(list, frame(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(clip, frame(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).margins(start = 58.dp, top = 96.dp, end = 58.dp, bottom = 24.dp))
        empty.visibility = GONE
        addView(empty, frame(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    fun open() {
        title.text = host.getString(R.string.notifs)
        hint.text = host.getString(R.string.notif_hint)
        index = 0
        scroll = 0f
        list.translationY = 0f
        isOpen = true
        visibility = VISIBLE
        Notifs.addListener(updater)
        sync()
        alpha = 0f
        animate().alpha(1f).setDuration(Motion.MED).setInterpolator(Motion.out).withLayer().start()
        post { focusAt(0, false) }
    }

    /** Rebuilds the list from the notifications the listener has collected. */
    fun sync() {
        if (!isOpen) return
        val access = dev.multix.tvhome.media.NowPlaying.hasAccess()
        list.removeAllViews()
        rows.clear()
        granted.clear()
        empty.visibility = GONE
        if (!access) {
            val row = ListRow(host, R.drawable.ic_bell).apply {
                setTitle(host.getString(R.string.notif_allow))
                onClick = { host.openListenerSettings() }
            }
            list.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 52.dp).apply { bottomMargin = 6.dp })
            granted.add(row)
            val note = SText(host, W.REGULAR, 13f, Colors.TEXT4).apply {
                text = host.getString(R.string.notif_need_hint, dev.multix.tvhome.core.Lang.brand(host))
                setPadding(6.dp, 10.dp, 6.dp, 6.dp)
            }
            list.addView(note)
            index = 0
            row.select(true, false)
            return
        }
        val items = Notifs.all
        if (items.isEmpty()) {
            empty.text = host.getString(R.string.notif_none)
            empty.visibility = VISIBLE
            return
        }
        for (it in items) {
            val row = NotifRow(host)
            row.setTitle(it.title.ifEmpty { it.label })
            row.setBody(if (it.title.isEmpty()) it.label else it.text)
            row.setWhen(format.format(Date(it.at)))
            row.onClick = { openApp(it.pkg) }
            Bg.load({ iconOf(it.pkg) }) { d -> row.setIcon(d) }
            list.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 66.dp).apply { bottomMargin = 6.dp })
            rows.add(row)
        }
        if (index >= rows.size) index = (rows.size - 1).coerceAtLeast(0)
        if (rows.isNotEmpty()) focusAt(index, false)
    }

    private fun iconOf(pkg: String): Drawable? = try {
        host.packageManager.getApplicationIcon(pkg)
    } catch (e: Exception) {
        null
    }

    private fun openApp(pkg: String) {
        val pm = host.packageManager
        val i = pm.getLaunchIntentForPackage(pkg)
        if (i == null) {
            try {
                host.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
            }
            return
        }
        try {
            host.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
        }
    }

    private fun count(): Int = if (granted.isNotEmpty()) granted.size else rows.size

    private fun focusAt(i: Int, animate: Boolean) {
        val n = count()
        if (n == 0) return
        index = i.coerceIn(0, n - 1)
        if (granted.isNotEmpty()) {
            granted.forEachIndexed { k, r -> r.select(k == index, animate) }
            return
        }
        rows.forEachIndexed { k, r -> r.select(k == index, animate) }
        val row = rows[index]
        val h = clip.height
        if (h == 0) { post { focusAt(index, false) }; return }
        val top = row.top + scroll
        val bottom = row.bottom + scroll
        var next = scroll
        val pad = 16.dp
        if (top < pad) next = pad - row.top.toFloat()
        if (bottom > h - pad) next = h - pad - row.bottom.toFloat()
        next = next.coerceIn(minOf(0f, (h - list.height).toFloat()), 0f)
        if (index == 0) next = 0f
        if (next == scroll) return
        scroll = next
        if (animate) list.animate().translationY(next).setDuration(Motion.SLOW).setInterpolator(Motion.out).start()
        else list.translationY = next
    }

    override fun onKey(e: KeyEvent): Boolean {
        val code = e.keyCode
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) dismiss()
            return true
        }
        if (e.action != KeyEvent.ACTION_DOWN) return false
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                move(-1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                move(1)
                return true
            }
            KeyEvent.KEYCODE_MENU -> {
                // The menu key also refreshes the list, which is handy after a notification is cleared elsewhere.
                sync()
                return true
            }
        }
        if (isConfirm(code) && e.repeatCount == 0) {
            if (granted.isNotEmpty()) {
                granted.getOrNull(index)?.click()
                return true
            }
            rows.getOrNull(index)?.click()
            return true
        }
        return false
    }

    private fun move(d: Int) {
        val n = count()
        if (n == 0) return
        val next = (index + d).coerceIn(0, n - 1)
        if (next == index) return
        index = next
        focusAt(index, true)
        host.navSound(if (d > 0) View.FOCUS_DOWN else View.FOCUS_UP)
    }

    override fun dismiss(animate: Boolean) {
        if (!isOpen) return
        isOpen = false
        Notifs.removeListener(updater)
        val done = Runnable { visibility = GONE; list.removeAllViews(); rows.clear(); granted.clear() }
        if (!animate) done.run() else animate().alpha(0f).setDuration(Motion.FAST).setInterpolator(Motion.accel)
            .withLayer().withEndAction(done).start()
        host.overlayClosed(this)
    }
}
