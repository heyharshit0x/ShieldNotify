package com.shieldnotify.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.shieldnotify.app.data.SettingsManager
import com.shieldnotify.app.domain.AppRepository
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

            postPlaceholderNotification(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Handle if needed
    }

    private fun postPlaceholderNotification(sbn: StatusBarNotification) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val pm = packageManager
        val appName = try {
            val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            "Locked app"
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(sbn.packageName)
        val pendingIntent = if (launchIntent != null) {
            android.app.PendingIntent.getActivity(
                this,
                sbn.packageName.hashCode(),
                launchIntent,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else {
            null
        }

        val placeholder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(appName)
            .setContentText("1 new notification")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(sbn.packageName.hashCode(), placeholder)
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
