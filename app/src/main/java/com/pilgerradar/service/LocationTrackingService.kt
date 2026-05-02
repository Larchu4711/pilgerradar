package com.pilgerradar.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.pilgerradar.MainActivity
import com.pilgerradar.data.local.SettingsStore
import com.pilgerradar.data.local.WaypointDao
import com.pilgerradar.data.model.Constants
import com.pilgerradar.data.model.LocationUpdate
import com.pilgerradar.data.model.RadarSettings
import com.pilgerradar.data.model.WaypointEntity
import com.pilgerradar.network.SocketManager
import com.pilgerradar.util.GeoUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "LocationService"
private const val CHANNEL_ID = "pilgerradar_location"
private const val NOTIFICATION_ID = 1001

@AndroidEntryPoint
class LocationTrackingService : Service() {

    @Inject lateinit var socketManager: SocketManager
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var waypointDao: WaypointDao

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var autoOffJob: Job? = null
    private var lastSettings: RadarSettings = RadarSettings()
    private var startedAt: Long = 0L
    private var lastSentAt: Long = 0L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
        Log.d(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startTracking()
            ACTION_STOP  -> { stopTracking(); return START_NOT_STICKY }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopTracking()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private fun startTracking() {
        scope.launch {
            val settings = settingsStore.flow.first().copy(isRadarActive = true)
            lastSettings = settings
            activeSettings.value = settings
            startedAt = System.currentTimeMillis()
            startForeground(NOTIFICATION_ID, buildNotification(settings))

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, Constants.LOCATION_UPDATE_MS)
                .setMinUpdateIntervalMillis(2_000L)
                .setWaitForAccurateLocation(false)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    val now = System.currentTimeMillis()

                    val (lat, lng) = if (lastSettings.locationBlur) {
                        GeoUtils.blur(loc.latitude) to GeoUtils.blur(loc.longitude)
                    } else loc.latitude to loc.longitude

                    val update = LocationUpdate(
                        lat = lat,
                        lng = lng,
                        accuracy = loc.accuracy,
                        bearing = loc.bearing,
                        speed = loc.speed * 3.6f,
                        altitude = loc.altitude
                    )
                    _currentLocation.value = update
                    lastSentAt = now

                    socketManager.sendLocationUpdate(update, lastSettings)

                    // Offline-Puffer: Wenn nicht verbunden -> in Room speichern
                    scope.launch {
                        val state = socketManager.connectionState.value
                        if (state != com.pilgerradar.data.model.ConnectionState.CONNECTED) {
                            waypointDao.insert(
                                WaypointEntity(
                                    lat = lat, lng = lng,
                                    accuracy = loc.accuracy,
                                    bearing = loc.bearing,
                                    speed = loc.speed * 3.6f,
                                    timestamp = now,
                                    synced = false
                                )
                            )
                        } else {
                            // beim Reconnect alle alten Punkte hochladen
                            val pending = waypointDao.unsynced()
                            if (pending.isNotEmpty()) {
                                pending.forEach { wp ->
                                    socketManager.sendLocationUpdate(
                                        LocationUpdate(
                                            lat = wp.lat, lng = wp.lng,
                                            accuracy = wp.accuracy, bearing = wp.bearing,
                                            speed = wp.speed, altitude = 0.0,
                                            timestamp = wp.timestamp
                                        ),
                                        lastSettings
                                    )
                                }
                                waypointDao.markSynced(pending.map { it.id })
                            }
                        }
                    }
                }
            }
            locationCallback = callback
            fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())

            socketManager.connect()
            socketManager.joinRadar(settings)

            autoOffJob?.cancel()
            autoOffJob = scope.launch {
                delay(settings.autoOffMinutes * 60_000L)
                Log.i(TAG, "Auto-Off after ${settings.autoOffMinutes} min")
                stopSelf()
            }
        }
    }

    private fun stopTracking() {
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        locationCallback = null
        autoOffJob?.cancel()
        socketManager.leaveRadar()
        activeSettings.value = lastSettings.copy(isRadarActive = false)
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Throwable) {}
        stopSelf()
        Log.d(TAG, "Tracking stopped")
    }

    private fun buildNotification(settings: RadarSettings): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, LocationTrackingService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val routeName = settings.selectedRoute.replaceFirstChar { it.uppercase() }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PilgerRadar aktiv")
            .setContentText("Camino $routeName · sichtbar fuer Pilger in der Naehe")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pi)
            .addAction(android.R.drawable.ic_delete, "Radar stoppen", stopPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "PilgerRadar Standortfreigabe",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Aktiv, solange der Radar laeuft"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "com.pilgerradar.START_TRACKING"
        const val ACTION_STOP  = "com.pilgerradar.STOP_TRACKING"

        private val _currentLocation = MutableStateFlow<LocationUpdate?>(null)
        val currentLocation: StateFlow<LocationUpdate?> = _currentLocation

        val activeSettings = MutableStateFlow(RadarSettings())
    }
}
