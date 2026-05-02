package com.pilgerradar.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.pilgerradar.data.model.WaypointEntity

@Database(
    entities = [
        WaypointEntity::class,
        ChatEntity::class,
        PoiEntity::class,
        PilgrimStatsEntity::class,
        WeatherCacheEntity::class,
        ElevationCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PilgerDatabase : RoomDatabase() {
    abstract fun waypointDao(): WaypointDao
    abstract fun chatDao(): ChatDao
    abstract fun poiDao(): PoiDao
    abstract fun statsDao(): StatsDao
    abstract fun weatherDao(): WeatherDao
    abstract fun elevationDao(): ElevationDao

    companion object {
        const val DB_NAME = "pilgerradar.db"
    }
}
