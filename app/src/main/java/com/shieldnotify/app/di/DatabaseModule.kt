package com.shieldnotify.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.shieldnotify.app.data.AppDatabase
import com.shieldnotify.app.data.ProtectedAppDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "shieldnotify_db"
        ).addMigrations(com.shieldnotify.app.data.MIGRATION_1_2)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL("INSERT INTO protected_apps (packageName) VALUES ('com.instagram.android')")
            }
        }).build()
    }

    @Provides
    fun provideProtectedAppDao(database: AppDatabase): ProtectedAppDao {
        return database.protectedAppDao()
    }
}
