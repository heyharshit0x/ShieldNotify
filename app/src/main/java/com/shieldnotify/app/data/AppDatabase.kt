package com.shieldnotify.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE protected_apps ADD COLUMN is_protected INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE protected_apps ADD COLUMN is_app_locked INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(entities = [ProtectedAppEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun protectedAppDao(): ProtectedAppDao
}
