package com.shieldnotify.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [ProtectedAppEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun protectedAppDao(): ProtectedAppDao
}
