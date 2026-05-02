package com.pilgerradar.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pilgerradar.data.model.WaypointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WaypointDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(waypoint: WaypointEntity): Long

    @Query("SELECT * FROM waypoints WHERE synced = 0 ORDER BY timestamp ASC")
    suspend fun unsynced(): List<WaypointEntity>

    @Query("UPDATE waypoints SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("DELETE FROM waypoints WHERE timestamp < :before")
    suspend fun pruneOlderThan(before: Long)

    @Query("SELECT COUNT(*) FROM waypoints")
    fun count(): Flow<Int>

    @Query("SELECT COALESCE(SUM(0.0), 0.0) FROM waypoints")
    suspend fun ping(): Double
}

@Dao
interface ChatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatEntity)

    @Query("SELECT * FROM chat_messages WHERE route = :route ORDER BY timestamp DESC LIMIT :limit")
    fun lastMessages(route: String, limit: Int = 100): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chat_messages WHERE route = :route ORDER BY timestamp ASC")
    suspend fun all(route: String): List<ChatEntity>

    @Query("DELETE FROM chat_messages WHERE timestamp < :before")
    suspend fun prune(before: Long)
}

@Dao
interface PoiDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pois: List<PoiEntity>)

    @Query("SELECT * FROM pois WHERE route = :route")
    suspend fun forRoute(route: String): List<PoiEntity>

    @Query("SELECT MAX(cachedAt) FROM pois WHERE route = :route")
    suspend fun lastCacheTime(route: String): Long?

    @Query("DELETE FROM pois WHERE route = :route")
    suspend fun clear(route: String)
}

@Dao
interface StatsDao {
    @Query("SELECT * FROM pilgrim_stats WHERE id = 0")
    fun observe(): Flow<PilgrimStatsEntity?>

    @Query("SELECT * FROM pilgrim_stats WHERE id = 0")
    suspend fun get(): PilgrimStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stats: PilgrimStatsEntity)
}

@Dao
interface WeatherDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: WeatherCacheEntity)

    @Query("SELECT * FROM weather_cache WHERE routeId = :routeId")
    suspend fun get(routeId: String): WeatherCacheEntity?
}

@Dao
interface ElevationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: ElevationCacheEntity)

    @Query("SELECT * FROM elevation_cache WHERE routeId = :routeId")
    suspend fun get(routeId: String): ElevationCacheEntity?
}
