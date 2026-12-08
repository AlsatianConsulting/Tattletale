package dev.alsatianconsulting.tattletale

import android.accessibilityservice.AccessibilityService
import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * The services an app offers so you can switch on its special access. Each
 * keeps what it saw in memory only, the last few dozen items, never on disk,
 * and only so Tattletale can show you what such an app receives.
 */

private fun <T> ConcurrentLinkedDeque<T>.keep(item: T, max: Int) {
    addFirst(item)
    while (size > max) pollLast()
}

/** Notification access: every notification posted by every app, as it arrives. */
class NotificationWatcher : NotificationListenerService() {
    data class Seen(val at: Long, val pkg: String, val title: String?, val text: String?, val sub: String?, val category: String?,
                    val actions: List<String>, val removed: Boolean)

    override fun onListenerConnected() { connected = this }
    override fun onListenerDisconnected() { if (connected === this) connected = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) { seen.keep(describe(sbn, false), 60) }
    override fun onNotificationRemoved(sbn: StatusBarNotification) { seen.keep(describe(sbn, true), 60) }

    companion object {
        @Volatile var connected: NotificationWatcher? = null
        val seen = ConcurrentLinkedDeque<Seen>()

        fun describe(sbn: StatusBarNotification, removed: Boolean): Seen {
            val e = sbn.notification.extras
            return Seen(sbn.postTime, sbn.packageName, e.getCharSequence("android.title")?.toString(),
                (e.getCharSequence("android.bigText") ?: e.getCharSequence("android.text"))?.toString(),
                e.getCharSequence("android.subText")?.toString(), sbn.notification.category,
                sbn.notification.actions.orEmpty().map { a -> a.title.toString() + if (a.remoteInputs?.isNotEmpty() == true) " (reply)" else "" },
                removed)
        }

        /** What is in the notification shade now. */
        fun active(): List<Seen> = connected?.activeNotifications?.map { describe(it, false) }.orEmpty()
    }
}

/** Accessibility: what is on screen in whatever app is in front, and every tap and text change. */
class ScreenWatcher : AccessibilityService() {
    data class Seen(val at: Long, val pkg: String, val type: String, val cls: String?, val text: String)

    override fun onServiceConnected() { connected = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { if (connected === this) connected = null; return super.onUnbind(intent) }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return // not what Tattletale itself shows
        val text = (e.text.joinToString(" ") + (e.contentDescription?.let { " [$it]" } ?: "")).trim()
        val type = AccessibilityEvent.eventTypeToString(e.eventType).removePrefix("TYPE_").lowercase().replace('_', ' ')
        if (text.isBlank() && e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        seen.keep(Seen(System.currentTimeMillis(), pkg, type, e.className?.toString(), text.take(300)), 80)
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            rootInActiveWindow?.let { root ->
                val lines = mutableListOf<String>()
                collect(root, lines, 0)
                if (lines.isNotEmpty()) screen = pkg to lines.take(60)
            }
        }
    }

    private fun collect(n: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (n == null || depth > 30 || out.size >= 60) return
        val t = n.text?.toString()?.trim().orEmpty()
        val d = n.contentDescription?.toString()?.trim().orEmpty()
        val tag = when {
            n.isPassword -> "[password field]"
            n.isEditable -> "[text field] $t"
            t.isNotEmpty() -> t
            d.isNotEmpty() -> "[$d]"
            else -> ""
        }
        if (tag.isNotBlank()) out += tag.take(160)
        for (i in 0 until n.childCount) collect(n.getChild(i), out, depth + 1)
    }

    companion object {
        @Volatile var connected: ScreenWatcher? = null
        val seen = ConcurrentLinkedDeque<Seen>()
        /** The last screen read in full: the app and its text, top to bottom. */
        @Volatile var screen: Pair<String, List<String>>? = null
    }
}

/** Device admin: Tattletale asks only to watch unlock attempts; it never locks or wipes. */
class AdminReceiver : DeviceAdminReceiver() {
    companion object {
        fun component(c: Context) = ComponentName(c, AdminReceiver::class.java)
    }
}
