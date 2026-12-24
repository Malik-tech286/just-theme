package dev.multix.tvhome.core

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * What is on the notification shade right now. The launcher's listener service
 * feeds it; without notification access the list simply stays empty and the
 * panel shows the instruction instead.
 */
object Notifs {
    class Item(val key: String, val pkg: String, val label: String, val title: String, val text: String, val at: Long)

    private val items = LinkedHashMap<String, Item>()
    private val listeners = ArrayList<() -> Unit>()
    private var service: NotificationListenerService? = null

    fun addListener(l: () -> Unit) { if (!listeners.contains(l)) listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }

    private fun changed() {
        val copy = listeners.toTypedArray()
        Bg.ui { for (l in copy) l() }
    }

    /** Newest first. */
    val all: List<Item> get() = items.values.sortedByDescending { it.at }

    fun attach(s: NotificationListenerService) {
        service = s
        items.clear()
        try {
            for (sbn in s.activeNotifications.orEmpty()) add(s, sbn)
        } catch (e: Exception) {
        }
        changed()
    }

    fun detach(s: NotificationListenerService) {
        if (service === s) service = null
    }

    fun posted(sbn: StatusBarNotification?) {
        val svc = service ?: return
        if (sbn == null || !add(svc, sbn)) return
        changed()
    }

    fun removed(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (items.remove(sbn.key) != null) changed()
    }

    private fun add(s: NotificationListenerService, sbn: StatusBarNotification): Boolean {
        val n = sbn.notification ?: return false
        if (sbn.packageName == s.packageName) return false
        // A group summary repeats the notifications inside it.
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        val e = n.extras ?: return false
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: e.getCharSequence(Notification.EXTRA_TEXT)
            ?: e.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))?.toString().orEmpty().trim()
        if (title.isEmpty() && text.isEmpty()) return false
        val label = try {
            Mem.label(s, s.packageManager, sbn.packageName)
        } catch (x: Exception) {
            sbn.packageName
        }
        items[sbn.key] = Item(sbn.key, sbn.packageName, label, title, text, sbn.postTime)
        return true
    }
}
