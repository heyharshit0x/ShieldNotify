package com.shieldnotify.app.domain

import kotlinx.coroutines.flow.Flow

interface AppRepository {
    fun getInstalledApps(): Flow<List<AppInfo>>
    fun getProtectedPackages(): Flow<List<String>>
    fun getLockedPackages(): Flow<List<String>>
    suspend fun toggleAppProtection(packageName: String, isProtected: Boolean)
    suspend fun toggleAppLock(packageName: String, isLocked: Boolean)
}
