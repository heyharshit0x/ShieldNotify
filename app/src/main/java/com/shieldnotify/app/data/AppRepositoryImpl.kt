package com.shieldnotify.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.shieldnotify.app.domain.AppInfo
import com.shieldnotify.app.domain.AppRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ProtectedAppDao
) : AppRepository {

    override fun getInstalledApps(): Flow<List<AppInfo>> {
        val packageManager = context.packageManager
        
        // Flow that queries installed apps and combines with protected status
        val appsFlow = flow {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
            
            val resolveInfos = packageManager.queryIntentActivities(mainIntent, 0)
            
            val apps = resolveInfos.mapNotNull { resolveInfo ->
                val packageName = resolveInfo.activityInfo.packageName
                if (packageName == context.packageName) return@mapNotNull null // Skip our own app
                
                AppInfo(
                    packageName = packageName,
                    appName = resolveInfo.loadLabel(packageManager).toString(),
                    icon = resolveInfo.loadIcon(packageManager),
                    isProtected = false,
                    isLocked = false
                )
            }.distinctBy { it.packageName }.sortedBy { it.appName.lowercase() }
            
            emit(apps)
        }.flowOn(Dispatchers.IO)

        return appsFlow.combine(dao.getAllProtectedPackages()) { apps, protectedList ->
            apps.map { it.copy(isProtected = protectedList.contains(it.packageName)) }
        }.combine(dao.getAllLockedPackages()) { apps, lockedList ->
            apps.map { it.copy(isLocked = lockedList.contains(it.packageName)) }
        }.flowOn(Dispatchers.Default)
    }

    override fun getProtectedPackages(): Flow<List<String>> {
        return dao.getAllProtectedPackages()
    }

    override fun getLockedPackages(): Flow<List<String>> {
        return dao.getAllLockedPackages()
    }

    override suspend fun toggleAppProtection(packageName: String, isProtected: Boolean) {
        val existing = dao.getApp(packageName)
        if (existing != null) {
            val updated = existing.copy(isProtected = isProtected)
            if (!updated.isProtected && !updated.isAppLocked) {
                dao.deleteByPackageName(packageName)
            } else {
                dao.insert(updated)
            }
        } else if (isProtected) {
            dao.insert(ProtectedAppEntity(packageName, isProtected = true, isAppLocked = false))
        }
    }

    override suspend fun toggleAppLock(packageName: String, isLocked: Boolean) {
        val existing = dao.getApp(packageName)
        if (existing != null) {
            val updated = existing.copy(isAppLocked = isLocked)
            if (!updated.isProtected && !updated.isAppLocked) {
                dao.deleteByPackageName(packageName)
            } else {
                dao.insert(updated)
            }
        } else if (isLocked) {
            dao.insert(ProtectedAppEntity(packageName, isProtected = false, isAppLocked = true))
        }
    }
}
