package com.shieldnotify.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.shieldnotify.app.domain.AppRepository
import com.shieldnotify.app.presentation.AppLockActivity
import com.shieldnotify.app.presentation.AppLockState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class ShieldAppLockService : Service() {

    @Inject
    lateinit var appRepository: AppRepository

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private lateinit var usageStatsManager: UsageStatsManager

    private val CHANNEL_ID = "ShieldAppLockServiceChannel"

    private var screenOffReceiver: android.content.BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        createNotificationChannel()

        val filter = android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)
        screenOffReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    AppLockState.temporarilyUnlockedPackage = null
                }
            }
        }
        registerReceiver(screenOffReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ShieldNotify AppLock")
            .setContentText("AppLock is actively protecting your privacy")
            .setSmallIcon(android.R.drawable.ic_secure)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(2, notification)
        startMonitoring()

        return START_STICKY
    }

    private fun startMonitoring() {
        serviceScope.launch {
            var lastForegroundApp = ""
            while (isActive) {
                val currentTime = System.currentTimeMillis()
                val events = usageStatsManager.queryEvents(currentTime - 1000, currentTime)
                val event = UsageEvents.Event()
                var currentForegroundApp = lastForegroundApp

                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND || event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        currentForegroundApp = event.packageName
                    }
                }

                if (currentForegroundApp.isNotEmpty() && currentForegroundApp != "com.shieldnotify.app" && currentForegroundApp != lastForegroundApp) {
                    checkAndLockApp(currentForegroundApp)
                }

                lastForegroundApp = currentForegroundApp
                delay(300)
            }
        }
    }

    private suspend fun checkAndLockApp(packageName: String) {
        val protectedApps = appRepository.getInstalledApps().first().filter { it.isLocked }.map { it.packageName }.toMutableSet()
        protectedApps.add("com.android.settings") // Hardcode settings

        if (protectedApps.contains(packageName)) {
            val unlockTimeout = 5 * 60 * 1000 // 5 minutes
            if (AppLockState.temporarilyUnlockedPackage == packageName && (System.currentTimeMillis() - AppLockState.unlockTimeMillis) < unlockTimeout) {
                return // Already unlocked recently
            }

            // Lock it!
            val lockIntent = Intent(this, AppLockActivity::class.java).apply {
                putExtra("EXTRA_PACKAGE_NAME", packageName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(lockIntent)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "App Lock Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        screenOffReceiver?.let { unregisterReceiver(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
