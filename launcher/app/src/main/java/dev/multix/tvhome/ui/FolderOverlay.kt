package dev.multix.tvhome.ui

import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.multix.tvhome.HomeActivity
import dev.multix.tvhome.R
import dev.multix.tvhome.apps.Apps
import dev.multix.tvhome.core.Colors
import dev.multix.tvhome.core.Folders
import dev.multix.tvhome.core.Motion
import dev.multix.tvhome.core.SText
import dev.multix.tvhome.core.W
import dev.multix.tvhome.core.dp
import dev.multix.tvhome.core.frame
import dev.multix.tvhome.core.margins
import dev.multix.tvhome.core.rounded

/**
 * The apps inside one folder, as a list. OK opens the app; MENU asks the
 * launcher to forget the folder. The folder itself is created from an app's
 * long press menu, so nothing here needs a keyboard.
 */
class FolderOverlay(host: HomeActivity) : OverlayView(host) {
    private val panel = LinearLayout(host)
    private val title = SText(host, W.MEDIUM, 22f, Colors.WHITE)
    private val note = SText(host, W.REGULAR, 13f, Colors.TEXT3)
    private val rows = ArrayList<ListRow>()
    private var index = 0
    private var name = ""

    init {
        val scrim = View(host)
        scrim.setBackgroundColor(0x99000000.toInt())
        addView(scrim, frame(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        panel.orientation = LinearLayout.VERTICAL
        panel.background = rounded(0xF21C1E23.toInt(), 18f.dp)
        panel.setPadding(12.dp, 14.dp, 12.dp, 14.dp)
        panel.elevation = 18f.dp
        panel.addView(title, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = 8.dp
            rightMargin = 8.dp
            bottomMargin = 8.dp
        })
        panel.addView(note, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = 8.dp
            rightMargin = 8.dp
            bottomMargin = 8.dp
        })
        addView(panel, frame(420.dp, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    fun open(folderName: String) {
        name = folderName
        title.text = folderName
        note.text = host.getString(R.string.f_open_hint)
        rows.clear()
        while (panel.childCount > 2) panel.removeViewAt(2)
        val folder = Folders.find(folderName)
        val apps = folder?.apps.orEmpty().mapNotNull { Apps.find(it) }
        for (e in apps) {
            val row = ListRow(host, null)
            row.setTitle(e.label)
            row.setValue(host.getString(R.string.f_open))
            row.onClick = { host.launch(e, row) }
            panel.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 44.dp).apply { bottomMargin = 4.dp })
            rows.add(row)
        }
        if (rows.isEmpty()) {
            note.text = host.getString(R.string.f_empty)
        }
        index = 0
        rows.forEachIndexed { i, r -> r.select(i == 0, false) }
        isOpen = true
        visibility = VISIBLE
        alpha = 0f
        scaleX = 0.96f
        scaleY = 0.96f
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Motion.MED).setInterpolator(Motion.out).start()
        requestFocus()
    }

    override fun onKey(e: KeyEvent): Boolean {
        val code = e.keyCode
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) dismiss()
            return true
        }
        if (e.action != KeyEvent.ACTION_DOWN) return false
        if (code == KeyEvent.KEYCODE_MENU) {
            Folders.delete(name)
            host.refreshDock()
            dismiss()
            return true
        }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                move(-1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                move(1)
                return true
            }
        }
        if (isConfirm(code) && e.repeatCount == 0) {
            rows.getOrNull(index)?.click()
            return true
        }
        return false
    }

    private fun move(d: Int) {
        if (rows.isEmpty()) return
        val next = (index + d).coerceIn(0, rows.size - 1)
        if (next == index) return
        rows[index].select(false, true)
        index = next
        rows[index].select(true, true)
        host.navSound(if (d > 0) View.FOCUS_DOWN else View.FOCUS_UP)
    }

    override fun dismiss(animate: Boolean) {
        if (!isOpen) return
        isOpen = false
        val done = Runnable { visibility = GONE }
        if (!animate) done.run() else animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(160)
            .setInterpolator(Motion.accel).withEndAction(done).start()
        host.overlayClosed(this)
    }
}
