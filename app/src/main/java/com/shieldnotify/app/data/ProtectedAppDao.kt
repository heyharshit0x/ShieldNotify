package com.shieldnotify.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtectedAppDao {
    @Query("SELECT packageName FROM protected_apps WHERE is_protected = 1")
    fun getAllProtectedPackages(): Flow<List<String>>

    @Query("SELECT packageName FROM protected_apps WHERE is_app_locked = 1")
    fun getAllLockedPackages(): Flow<List<String>>

    @Query("SELECT * FROM protected_apps WHERE packageName = :packageName")
    suspend fun getApp(packageName: String): ProtectedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ProtectedAppEntity)

    @Query("DELETE FROM protected_apps WHERE packageName = :packageName")
    suspend fun deleteByPackageName(packageName: String)
}
