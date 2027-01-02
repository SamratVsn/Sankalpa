package com.samratvsn.sankalpa.data.local.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.samratvsn.sankalpa.domain.model.ThemeMode
import com.samratvsn.sankalpa.domain.model.TodoPriority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** App preferences stored in DataStore (`settings`): theme, daily nudge, default todo priority. */
@Singleton
class ThemePreferences @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val context: Context = context

    val themeMode: Flow<ThemeMode> = context.settingsDataStore.data.map { prefs ->
        val stored = prefs[KEY_THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    val notificationsEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATIONS_ENABLED] ?: false
    }

    val defaultTaskPriority: Flow<TodoPriority> = context.settingsDataStore.data.map { prefs ->
        val stored = prefs[KEY_DEFAULT_PRIORITY]
        TodoPriority.entries.firstOrNull { it.name == stored } ?: TodoPriority.MEDIUM
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setDefaultTaskPriority(priority: TodoPriority) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_PRIORITY] = priority.name
        }
    }

    /** Incremental pull cursor for a specific signed-in user; kept per user to avoid cross-account leaks. */
    suspend fun syncLastPulledAt(userId: String): Long =
        context.settingsDataStore.data.first()[lastPulledKey(userId)] ?: 0L

    suspend fun setSyncLastPulledAt(userId: String, epochMillis: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[lastPulledKey(userId)] = epochMillis.coerceAtLeast(0L)
        }
    }

    private fun lastPulledKey(userId: String) = longPreferencesKey("sync_last_pulled_at_$userId")

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val KEY_DEFAULT_PRIORITY = stringPreferencesKey("default_task_priority")
    }
}
