package com.pilgerradar.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.pilgerradar.BuildConfig
import com.pilgerradar.data.local.ChatDao
import com.pilgerradar.data.local.ElevationDao
import com.pilgerradar.data.local.PilgerDatabase
import com.pilgerradar.data.local.PoiDao
import com.pilgerradar.data.local.SettingsStore
import com.pilgerradar.data.local.StatsDao
import com.pilgerradar.data.local.WaypointDao
import com.pilgerradar.data.local.WeatherDao
import com.pilgerradar.data.remote.ElevationApi
import com.pilgerradar.data.remote.OverpassApi
import com.pilgerradar.data.remote.WeatherApi
import com.pilgerradar.network.SocketManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().setLenient().create()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
                    else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideSocketManager(gson: Gson): SocketManager = SocketManager(gson)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PilgerDatabase =
        Room.databaseBuilder(context, PilgerDatabase::class.java, PilgerDatabase.DB_NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideWaypointDao(db: PilgerDatabase): WaypointDao = db.waypointDao()
    @Provides fun provideChatDao(db: PilgerDatabase): ChatDao = db.chatDao()
    @Provides fun providePoiDao(db: PilgerDatabase): PoiDao = db.poiDao()
    @Provides fun provideStatsDao(db: PilgerDatabase): StatsDao = db.statsDao()
    @Provides fun provideWeatherDao(db: PilgerDatabase): WeatherDao = db.weatherDao()
    @Provides fun provideElevationDao(db: PilgerDatabase): ElevationDao = db.elevationDao()

    @Provides
    @Singleton
    fun provideSettingsStore(@ApplicationContext context: Context): SettingsStore =
        SettingsStore(context)

    @Provides
    @Singleton
    fun provideOverpassApi(client: OkHttpClient): OverpassApi = OverpassApi(client)

    @Provides
    @Singleton
    fun provideElevationApi(client: OkHttpClient): ElevationApi = ElevationApi(client)

    @Provides
    @Singleton
    fun provideWeatherApi(client: OkHttpClient): WeatherApi =
        WeatherApi(client, BuildConfig.OPENWEATHER_API_KEY)
}
