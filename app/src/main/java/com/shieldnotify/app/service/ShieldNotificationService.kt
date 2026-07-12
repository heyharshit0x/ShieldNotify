package com.shieldnotify.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import com.shieldnotify.app.data.SettingsManager
import com.shieldnotify.app.domain.AppRepository
import com.shieldnotify.app.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ShieldNotificationService : NotificationListenerService() {

    @Inject
    lateinit var appRepository: AppRepository

    @Inject
    lateinit var settingsManager: SettingsManager

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val channelId = "shield_notify_channel"
    private var isEnabled = true
    private var protectedPackages = emptySet<String>()
    private val packageNotificationKeys = mutableMapOf<String, MutableSet<String>>()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        serviceScope.launch {
            settingsManager.isGloballyEnabled.collect { enabled ->
                isEnabled = enabled
            }
        }
        serviceScope.launch {
            appRepository.getProtectedPackages().collect { packages ->
                protectedPackages = packages.toSet()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isEnabled) return

        // Ignore our own notifications to prevent infinite loops
        if (sbn.packageName == packageName) return

        // Ignore ongoing notifications (like music players, foreground services)
        if (sbn.isOngoing) return

        if (protectedPackages.contains(sbn.packageName)) {
            // Cancel immediately!
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                cancelNotification(sbn.key)
            }
            
            // Also cancel any other active notifications from this package just in case
            try {
                activeNotifications?.forEach { activeSbn ->
                    if (activeSbn.packageName == sbn.packageName) {
                        cancelNotification(activeSbn.key)
                    }
                }
            } catch (e: Exception) {}

            val keys = packageNotificationKeys.getOrPut(sbn.packageName) { mutableSetOf() }
            keys.add(sbn.key)

            postPlaceholderNotification(sbn.packageName, keys.size)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) {
            val targetPackage = packageNotificationKeys.keys.find { it.hashCode() == sbn.id }
            if (targetPackage != null) {
                packageNotificationKeys.remove(targetPackage)
            }
        }
    }

    private fun postPlaceholderNotification(targetPackage: String, count: Int) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val pm = packageManager
        var appName = "Locked app"
        var appIconBitmap: android.graphics.Bitmap? = null
        try {
            val appInfo = pm.getApplicationInfo(targetPackage, 0)
            appName = pm.getApplicationLabel(appInfo).toString()
            appIconBitmap = pm.getApplicationIcon(appInfo).toBitmap()
        } catch (e: Exception) {
            // Ignore
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
        val pendingIntent = if (launchIntent != null) {
            android.app.PendingIntent.getActivity(
                this,
                targetPackage.hashCode(),
                launchIntent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else {
            null
        }

        val text = if (count > 1) "$count new notifications" else "1 new notification"

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(appName)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            
        if (appIconBitmap != null) {
            builder.setLargeIcon(appIconBitmap)
        }

        notificationManager.notify(targetPackage.hashCode(), builder.build())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Protected Notifications"
            val descriptionText = "Shows placeholder notifications for protected apps"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
