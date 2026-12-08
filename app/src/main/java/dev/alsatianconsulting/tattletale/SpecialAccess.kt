package dev.alsatianconsulting.tattletale

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/**
 * The switches in Settings › Apps › Special app access, each with how to
 * tell whether Tattletale has it and the screen that turns it on.
 */
enum class Special(val title: String) {
    Usage("Usage access"),
    Notifications("Notification access"),
    Accessibility("Accessibility"),
    AllFiles("All files access"),
    Overlay("Display over other apps"),
    InstallApps("Install unknown apps"),
    WriteSettings("Modify system settings"),
    ExactAlarms("Alarms & reminders"),
    Dnd("Do Not Disturb access"),
    DeviceAdmin("Device admin"),
    Battery("Unrestricted battery"),
    Health("Health Connect");

    fun granted(c: Context): Boolean = when (this) {
        Usage -> c.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
        Notifications -> NotificationManagerCompatShim.listenerEnabled(c)
        Accessibility -> c.getSystemService(AccessibilityManager::class.java).getEnabledAccessibilityServiceList(-1)
            .any { it.resolveInfo.serviceInfo.packageName == c.packageName }
        AllFiles -> Environment.isExternalStorageManager()
        Overlay -> Settings.canDrawOverlays(c)
        InstallApps -> c.packageManager.canRequestPackageInstalls()
        WriteSettings -> Settings.System.canWrite(c)
        ExactAlarms -> c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        Dnd -> c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        DeviceAdmin -> c.getSystemService(DevicePolicyManager::class.java).isAdminActive(AdminReceiver.component(c))
        Battery -> c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
        Health -> HealthProbe.allGranted(c)
    }

    /** The Settings screen that turns it on for Tattletale (Health asks through its own contract). */
    fun intent(c: Context): Intent? {
        val pkg = Uri.parse("package:${c.packageName}")
        return when (this) {
            Usage -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData(pkg)
            Notifications -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(c, NotificationWatcher::class.java).flattenToString())
            Accessibility -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            AllFiles -> Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).setData(pkg)
            Overlay -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).setData(pkg)
            InstallApps -> Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).setData(pkg)
            WriteSettings -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).setData(pkg)
            ExactAlarms -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(pkg)
            Dnd -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            DeviceAdmin -> Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AdminReceiver.component(c))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Tattletale shows what a device admin app can see. It never locks or wipes the phone; turn it off again in Settings › Security › Device admin apps.")
            Battery -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            Health -> null
        }
    }
}

object NotificationManagerCompatShim {
    fun listenerEnabled(c: Context): Boolean =
        c.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(c, NotificationWatcher::class.java))
}
