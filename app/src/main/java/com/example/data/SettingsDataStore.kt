package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tamimDataStore: DataStore<Preferences> by preferencesDataStore(name = "tamim_settings")

data class ServerSettings(
    val defaultLinkMode: LinkMode = LinkMode.PUBLIC_CLOUD,
    val preferredPort: Int = 8080,
    val defaultExpiry: ExpiryPreset = ExpiryPreset.TWENTY_FOUR_HOURS,
    val autoStartServer: Boolean = false,
    val compactHistory: Boolean = false,
    val defaultSort: SortOption = SortOption.NEWEST,
    val includeSystemApps: Boolean = false
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DEFAULT_LINK_MODE = stringPreferencesKey("default_link_mode")
        val PREFERRED_PORT = intPreferencesKey("preferred_port")
        val DEFAULT_EXPIRY = stringPreferencesKey("default_expiry")
        val AUTO_START_SERVER = booleanPreferencesKey("auto_start_server")
        val COMPACT_HISTORY = booleanPreferencesKey("compact_history")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val INCLUDE_SYSTEM_APPS = booleanPreferencesKey("include_system_apps")
    }

    val settings: Flow<ServerSettings> = context.tamimDataStore.data.map { prefs ->
        ServerSettings(
            defaultLinkMode = prefs[Keys.DEFAULT_LINK_MODE]?.let {
                runCatching { LinkMode.valueOf(it) }.getOrNull()
            } ?: LinkMode.PUBLIC_CLOUD,
            preferredPort = (prefs[Keys.PREFERRED_PORT] ?: 8080).coerceIn(1024, 65535),
            defaultExpiry = prefs[Keys.DEFAULT_EXPIRY]?.let {
                runCatching { ExpiryPreset.valueOf(it) }.getOrNull()
            } ?: ExpiryPreset.TWENTY_FOUR_HOURS,
            autoStartServer = prefs[Keys.AUTO_START_SERVER] ?: false,
            compactHistory = prefs[Keys.COMPACT_HISTORY] ?: false,
            defaultSort = prefs[Keys.DEFAULT_SORT]?.let {
                runCatching { SortOption.valueOf(it) }.getOrNull()
            } ?: SortOption.NEWEST,
            includeSystemApps = prefs[Keys.INCLUDE_SYSTEM_APPS] ?: false
        )
    }

    suspend fun setDefaultLinkMode(mode: LinkMode) {
        context.tamimDataStore.edit { it[Keys.DEFAULT_LINK_MODE] = mode.name }
    }

    suspend fun setPreferredPort(port: Int) {
        context.tamimDataStore.edit { it[Keys.PREFERRED_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setDefaultExpiry(preset: ExpiryPreset) {
        context.tamimDataStore.edit { it[Keys.DEFAULT_EXPIRY] = preset.name }
    }

    suspend fun setAutoStartServer(enabled: Boolean) {
        context.tamimDataStore.edit { it[Keys.AUTO_START_SERVER] = enabled }
    }

    suspend fun setCompactHistory(compact: Boolean) {
        context.tamimDataStore.edit { it[Keys.COMPACT_HISTORY] = compact }
    }

    suspend fun setDefaultSort(sortOption: SortOption) {
        context.tamimDataStore.edit { it[Keys.DEFAULT_SORT] = sortOption.name }
    }

    suspend fun setIncludeSystemApps(include: Boolean) {
        context.tamimDataStore.edit { it[Keys.INCLUDE_SYSTEM_APPS] = include }
    }
}
