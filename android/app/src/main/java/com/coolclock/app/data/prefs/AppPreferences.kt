package com.coolclock.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "coolclock_prefs")

class AppPreferences(private val context: Context) {
    companion object {
        private val KEY_HOST = stringPreferencesKey("device_host")
        private val KEY_GH_REPO = stringPreferencesKey("github_repo")
    }

    val deviceHost: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_HOST] ?: "coolclock.local"
    }

    val githubRepo: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_GH_REPO] ?: "nikybiasion/Time"
    }

    suspend fun setDeviceHost(host: String) {
        context.dataStore.edit { it[KEY_HOST] = host.trim() }
    }

    suspend fun setGithubRepo(repo: String) {
        context.dataStore.edit { it[KEY_GH_REPO] = repo.trim() }
    }
}
