package com.pilgerradar.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pilgerradar.data.model.RadarSettings
import com.pilgerradar.data.model.Visibility
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "pilger_settings")

@Singleton
class SettingsStore @Inject constructor(private val context: Context) {

    private object K {
        val DISPLAY_NAME    = stringPreferencesKey("display_name")
        val AVATAR_EMOJI    = stringPreferencesKey("avatar_emoji")
        val IS_ANONYMOUS    = booleanPreferencesKey("is_anonymous")
        val LOCATION_BLUR   = booleanPreferencesKey("location_blur")
        val VISIBILITY      = stringPreferencesKey("visibility")
        val SELECTED_ROUTE  = stringPreferencesKey("selected_route")
        val AUTO_OFF_MIN    = intPreferencesKey("auto_off_min")
        val POI_FILTERS     = stringSetPreferencesKey("poi_filters")
    }

    val flow: Flow<RadarSettings> = context.dataStore.data.map { prefs ->
        prefs.toRadarSettings()
    }

    private fun Preferences.toRadarSettings(): RadarSettings = RadarSettings(
        isRadarActive   = false,
        isAnonymous     = this[K.IS_ANONYMOUS] ?: true,
        displayName     = this[K.DISPLAY_NAME] ?: "Pilgrim",
        avatarEmoji     = this[K.AVATAR_EMOJI] ?: "🐚",
        locationBlur    = this[K.LOCATION_BLUR] ?: true,
        visibility      = runCatching {
            Visibility.valueOf(this[K.VISIBILITY] ?: Visibility.ALL.name)
        }.getOrDefault(Visibility.ALL),
        selectedRoute   = this[K.SELECTED_ROUTE] ?: "frances",
        autoOffMinutes  = this[K.AUTO_OFF_MIN] ?: 120,
        poiFilters      = this[K.POI_FILTERS] ?: setOf("ALBERGUE", "WATER", "CAFE", "PHARMACY")
    )

    suspend fun setDisplayName(name: String)         = context.dataStore.edit { it[K.DISPLAY_NAME]   = name }
    suspend fun setAvatarEmoji(emoji: String)        = context.dataStore.edit { it[K.AVATAR_EMOJI]   = emoji }
    suspend fun setAnonymous(value: Boolean)         = context.dataStore.edit { it[K.IS_ANONYMOUS]   = value }
    suspend fun setLocationBlur(value: Boolean)      = context.dataStore.edit { it[K.LOCATION_BLUR]  = value }
    suspend fun setVisibility(value: Visibility)     = context.dataStore.edit { it[K.VISIBILITY]     = value.name }
    suspend fun setSelectedRoute(routeId: String)    = context.dataStore.edit { it[K.SELECTED_ROUTE] = routeId }
    suspend fun setAutoOffMinutes(value: Int)        = context.dataStore.edit { it[K.AUTO_OFF_MIN]   = value }
    suspend fun setPoiFilters(value: Set<String>)    = context.dataStore.edit { it[K.POI_FILTERS]    = value }
}
