package com.shieldnotify.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "protected_apps")
data class ProtectedAppEntity(
    @PrimaryKey val packageName: String,
    @ColumnInfo(name = "is_protected", defaultValue = "1") val isProtected: Boolean = true,
    @ColumnInfo(name = "is_app_locked", defaultValue = "0") val isAppLocked: Boolean = false
)
