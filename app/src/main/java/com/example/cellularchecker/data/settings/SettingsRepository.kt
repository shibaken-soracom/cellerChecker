package com.example.cellularchecker.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

object SettingsRepository {
    private val KEY_UNIFIED_ENDPOINT_ENABLED = booleanPreferencesKey("unified_endpoint_enabled")

    fun unifiedEndpointEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_UNIFIED_ENDPOINT_ENABLED] ?: false }

    suspend fun setUnifiedEndpointEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_UNIFIED_ENDPOINT_ENABLED] = enabled }
    }
}
