package com.shieldnotify.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val IS_GLOBALLY_ENABLED = booleanPreferencesKey("is_globally_enabled")
    }

    val isGloballyEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[IS_GLOBALLY_ENABLED] ?: true
        }

    suspend fun setGloballyEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_GLOBALLY_ENABLED] = enabled
        }
    }
}
