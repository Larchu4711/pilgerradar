package com.pilgerradar.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatEntity(
    @PrimaryKey val id: String,
    val text: String,
    val sender: String,
    val flag: String?,
    val route: String,
    val timestamp: Long,
    val isOwn: Boolean,
    val lat: Double?,
    val lng: Double?
)

@Entity(tableName = "pois")
data class PoiEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val lat: Double,
    val lng: Double,
    val description: String?,
    val rating: Float?,
    val isOpen: Boolean?,
    val route: String,
    val cachedAt: Long
)

@Entity(tableName = "pilgrim_stats")
data class PilgrimStatsEntity(
    @PrimaryKey val id: Int = 0,
    val kilometers: Double = 0.0,
    val activeDays: Int = 0,
    val routesVisited: String = "",            // CSV
    val pilgrimsMet: Int = 0,
    val chatMessagesSent: Int = 0,
    val firstSessionAt: Long? = null,
    val lastSessionAt: Long? = null,
    val earlyBird: Boolean = false,
    val nightOwl: Boolean = false,
    val sessions: Int = 0,
    val reachedFisterra: Boolean = false
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val routeId: String,
    val payload: String,                       // JSON-Blob
    val cachedAt: Long
)

@Entity(tableName = "elevation_cache")
data class ElevationCacheEntity(
    @PrimaryKey val routeId: String,
    val payload: String,                       // JSON-Array Float
    val cachedAt: Long
)
