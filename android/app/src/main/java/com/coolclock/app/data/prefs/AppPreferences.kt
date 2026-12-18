package com.coolclock.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "coolclock_prefs")

class AppPreferences(private val context: Context) {
    companion object {
        private val KEY_HOST = stringPreferencesKey("device_host")
        private val KEY_GH_REPO = stringPreferencesKey("github_repo")
        private val KEY_ALARM_NOTIF = booleanPreferencesKey("alarm_notifications_enabled")
    }

    val deviceHost: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_HOST] ?: "coolclock.local"
    }

    val githubRepo: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_GH_REPO] ?: "nikybiasion/Time"
    }

    val alarmNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ALARM_NOTIF] ?: true
    }

    suspend fun getDeviceHostSync(): String = deviceHost.first()

    suspend fun setDeviceHost(host: String) {
        context.dataStore.edit { it[KEY_HOST] = host.trim() }
    }

    suspend fun setGithubRepo(repo: String) {
        context.dataStore.edit { it[KEY_GH_REPO] = repo.trim() }
    }

    suspend fun setAlarmNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_ALARM_NOTIF] = enabled }
    }
}
