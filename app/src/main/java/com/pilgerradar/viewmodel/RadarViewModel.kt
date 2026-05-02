package com.pilgerradar.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pilgerradar.data.local.ElevationCacheEntity
import com.pilgerradar.data.local.ElevationDao
import com.pilgerradar.data.local.PoiDao
import com.pilgerradar.data.local.PoiEntity
import com.pilgerradar.data.local.SettingsStore
import com.pilgerradar.data.local.StatsDao
import com.pilgerradar.data.local.WeatherCacheEntity
import com.pilgerradar.data.local.WeatherDao
import com.pilgerradar.data.local.PilgrimStatsEntity
import com.pilgerradar.data.local.ChatDao
import com.pilgerradar.data.local.ChatEntity
import com.pilgerradar.data.model.Badge
import com.pilgerradar.data.model.Badges
import com.pilgerradar.data.model.CaminoRoute
import com.pilgerradar.data.model.CaminoRoutes
import com.pilgerradar.data.model.ChatMessage
import com.pilgerradar.data.model.ConnectionState
import com.pilgerradar.data.model.Constants
import com.pilgerradar.data.model.Etappe
import com.pilgerradar.data.model.LocationUpdate
import com.pilgerradar.data.model.PilgerLocation
import com.pilgerradar.data.model.PilgrimStats
import com.pilgerradar.data.model.Poi
import com.pilgerradar.data.model.PoiType
import com.pilgerradar.data.model.RadarSettings
import com.pilgerradar.data.model.Visibility
import com.pilgerradar.data.model.WeatherForecast
import com.pilgerradar.data.model.WeatherSlot
import com.pilgerradar.data.remote.ElevationApi
import com.pilgerradar.data.remote.OverpassApi
import com.pilgerradar.data.remote.WeatherApi
import com.pilgerradar.map.GpxParser
import com.pilgerradar.network.SocketEvent
import com.pilgerradar.network.SocketManager
import com.pilgerradar.service.LocationTrackingService
import com.pilgerradar.util.GeoUtils
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import javax.inject.Inject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class RadarUiState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val isRadarActive: Boolean = false,
    val pilgrims: Map<String, PilgerLocation> = emptyMap(),
    val pilgrimCounts: Map<String, Int> = emptyMap(),
    val myLocation: LocationUpdate? = null,
    val settings: RadarSettings = RadarSettings(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatUnread: Int = 0,
    val statusMessage: String? = null,
    val selectedRoute: CaminoRoute = CaminoRoutes.all.first(),
    val routeTrack: List<LatLng> = emptyList(),
    val pois: List<Poi> = emptyList(),
    val poiFilters: Set<PoiType> = setOf(PoiType.ALBERGUE, PoiType.WATER, PoiType.CAFE, PoiType.PHARMACY),
    val etappen: List<Etappe> = emptyList(),
    val weather: WeatherForecast? = null,
    val stats: PilgrimStats = PilgrimStats(),
    val badges: List<Badge> = emptyList(),
    val toast: String? = null
)

@HiltViewModel
class RadarViewModel @Inject constructor(
    application: Application,
    private val socketManager: SocketManager,
    private val settingsStore: SettingsStore,
    private val poiDao: PoiDao,
    private val chatDao: ChatDao,
    private val statsDao: StatsDao,
    private val weatherDao: WeatherDao,
    private val elevationDao: ElevationDao,
    private val overpassApi: OverpassApi,
    private val elevationApi: ElevationApi,
    private val weatherApi: WeatherApi,
    private val gpxParser: GpxParser,
    private val gson: Gson
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    init {
        observeSocket()
        observeConnection()
        observePilgrimCounts()
        observeMyLocation()
        observeSettings()
        observeStats()
        loadInitialRoute()
        socketManager.connect()
    }

    // ─── Observe ──────────────────────────────────────────────────────────

    private fun observeSocket() {
        viewModelScope.launch {
            socketManager.events.collect { event ->
                when (event) {
                    is SocketEvent.Snapshot -> _uiState.update {
                        it.copy(pilgrims = event.pilgrims.associateBy { p -> p.socketId })
                    }
                    is SocketEvent.PilgerUpdate -> _uiState.update {
                        it.copy(pilgrims = it.pilgrims + (event.pilgrim.socketId to event.pilgrim))
                    }
                    is SocketEvent.PilgerLeft -> _uiState.update {
                        it.copy(pilgrims = it.pilgrims - event.socketId)
                    }
                    is SocketEvent.NewChatMessage -> {
                        _uiState.update { st ->
                            val list = (st.chatMessages + event.message).takeLast(Constants.CHAT_HISTORY_MAX)
                            st.copy(
                                chatMessages = list,
                                chatUnread = if (event.message.isOwn) st.chatUnread else st.chatUnread + 1
                            )
                        }
                        // persist chat
                        viewModelScope.launch(Dispatchers.IO) {
                            chatDao.insert(
                                ChatEntity(
                                    id = event.message.id,
                                    text = event.message.text,
                                    sender = event.message.sender,
                                    flag = event.message.flag,
                                    route = event.message.route,
                                    timestamp = event.message.timestamp,
                                    isOwn = event.message.isOwn,
                                    lat = event.message.lat,
                                    lng = event.message.lng
                                )
                            )
                        }
                        if (event.message.isOwn) bumpStatChat()
                    }
                    is SocketEvent.PilgrimCount -> _uiState.update {
                        it.copy(pilgrimCounts = event.countsByRoute)
                    }
                    is SocketEvent.SosAlert -> _uiState.update {
                        it.copy(toast = "🆘 SOS von ${event.sender} - ${event.message}")
                    }
                    is SocketEvent.ConnectedReal -> _uiState.update {
                        it.copy(connectionState = ConnectionState.CONNECTED, statusMessage = null)
                    }
                    is SocketEvent.Connecting -> _uiState.update {
                        it.copy(connectionState = ConnectionState.CONNECTING)
                    }
                    is SocketEvent.Disconnected -> _uiState.update {
                        it.copy(connectionState = ConnectionState.DISCONNECTED, statusMessage = "Verbindung unterbrochen - Reconnect laeuft...")
                    }
                    is SocketEvent.DemoStarted -> _uiState.update {
                        it.copy(connectionState = ConnectionState.DEMO, statusMessage = "Demo-Modus aktiv (Pilger werden simuliert)")
                    }
                    is SocketEvent.Error -> _uiState.update {
                        it.copy(statusMessage = "Fehler: ${event.message}")
                    }
                }
            }
        }
    }

    private fun observeConnection() {
        viewModelScope.launch {
            socketManager.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
            }
        }
    }

    private fun observePilgrimCounts() {
        viewModelScope.launch {
            socketManager.pilgrimCounts.collect { c ->
                _uiState.update { it.copy(pilgrimCounts = c) }
            }
        }
    }

    private fun observeMyLocation() {
        viewModelScope.launch {
            LocationTrackingService.currentLocation.collect { loc ->
                _uiState.update { it.copy(myLocation = loc) }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsStore.flow.collect { s ->
                val route = CaminoRoutes.byId(s.selectedRoute)
                val poiFilters = s.poiFilters.mapNotNull { runCatching { PoiType.valueOf(it) }.getOrNull() }.toSet()
                _uiState.update {
                    it.copy(
                        settings = s.copy(isRadarActive = it.isRadarActive),
                        selectedRoute = route,
                        poiFilters = poiFilters.ifEmpty { it.poiFilters }
                    )
                }
            }
        }
    }

    private fun observeStats() {
        viewModelScope.launch(Dispatchers.IO) {
            statsDao.observe().collect { entity ->
                val stats = entity?.toModel() ?: PilgrimStats()
                _uiState.update {
                    it.copy(stats = stats, badges = Badges.evaluate(stats))
                }
            }
        }
    }

    // ─── Initial route load ───────────────────────────────────────────────

    private fun loadInitialRoute() {
        viewModelScope.launch(Dispatchers.IO) {
            val s = settingsStore.flow
            // Erstes Settings-Snapshot holen wir nicht synchron — aber wir koennen die Default-Route laden
            val routeId = "frances"
            applyRoute(routeId)
        }
    }

    fun selectRoute(routeId: String) {
        viewModelScope.launch {
            settingsStore.setSelectedRoute(routeId)
            applyRoute(routeId)
            if (_uiState.value.isRadarActive) {
                socketManager.joinRadar(_uiState.value.settings.copy(selectedRoute = routeId, isRadarActive = true))
            }
        }
    }

    private suspend fun applyRoute(routeId: String) {
        val route = CaminoRoutes.byId(routeId)
        val track = withContext(Dispatchers.IO) { gpxParser.loadFromAssets(route.gpxAsset) }
        socketManager.configureDemoTrack(routeId, track)
        _uiState.update {
            it.copy(
                selectedRoute = route,
                routeTrack = track,
                pilgrims = emptyMap(),
                etappen = computeEtappen(route, track)
            )
        }
        loadCachedPois(routeId)
        refreshPois(route, track)
        refreshWeather(route, track)
        refreshElevation(route, track)
    }

    // ─── POIs ─────────────────────────────────────────────────────────────

    private suspend fun loadCachedPois(routeId: String) {
        withContext(Dispatchers.IO) {
            val cached = poiDao.forRoute(routeId).map { it.toModel() }
            _uiState.update { it.copy(pois = cached) }
        }
    }

    private fun refreshPois(route: CaminoRoute, track: List<LatLng>) {
        if (track.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val last = poiDao.lastCacheTime(route.id) ?: 0L
            val maxAge = Constants.POI_CACHE_HOURS * 3_600_000L
            if (System.currentTimeMillis() - last < maxAge) return@launch
            val bbox = GeoUtils.bbox(track)
            val pois = overpassApi.fetch(route, bbox)
            if (pois.isNotEmpty()) {
                poiDao.clear(route.id)
                poiDao.insertAll(pois)
                _uiState.update { it.copy(pois = pois.map { e -> e.toModel() }) }
            }
        }
    }

    fun togglePoiFilter(type: PoiType) {
        val current = _uiState.value.poiFilters
        val next = if (type in current) current - type else current + type
        _uiState.update { it.copy(poiFilters = next) }
        viewModelScope.launch { settingsStore.setPoiFilters(next.map { it.name }.toSet()) }
    }

    // ─── Etappen + Höhenprofil ────────────────────────────────────────────

    private fun computeEtappen(route: CaminoRoute, track: List<LatLng>): List<Etappe> {
        if (track.size < 2) return emptyList()
        val total = GeoUtils.totalLengthKm(track)
        val perStage = 25.0
        val n = max(1, (total / perStage).toInt())
        val stops = (0..n).map { i -> GeoUtils.positionOnRoute(track, i.toFloat() / n) }
        return (0 until n).map { i ->
            Etappe(
                index = i + 1,
                from = if (i == 0) route.startName else "Etappe ${i}",
                to = if (i == n - 1) route.endName else "Etappe ${i + 1}",
                distanceKm = GeoUtils.haversineKm(stops[i], stops[i + 1]),
                ascentM = 0,
                descentM = 0
            )
        }
    }

    private fun refreshElevation(route: CaminoRoute, track: List<LatLng>) {
        if (track.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val cached = elevationDao.get(route.id)
            val maxAge = 7L * 24 * 3_600_000
            val elevations: List<Float> = if (cached != null && System.currentTimeMillis() - cached.cachedAt < maxAge) {
                runCatching {
                    val type = object : TypeToken<List<Float>>() {}.type
                    gson.fromJson<List<Float>>(cached.payload, type)
                }.getOrDefault(emptyList())
            } else {
                val sample = GeoUtils.sampleEvery(track, 1.5)
                val fetched = elevationApi.lookup(sample)
                if (fetched.isNotEmpty()) {
                    elevationDao.put(
                        ElevationCacheEntity(
                            routeId = route.id,
                            payload = gson.toJson(fetched),
                            cachedAt = System.currentTimeMillis()
                        )
                    )
                }
                fetched
            }
            if (elevations.size < 2) return@launch
            val etappen = _uiState.value.etappen
            if (etappen.isEmpty()) return@launch
            val perStage = elevations.size.toFloat() / etappen.size
            val updated = etappen.mapIndexed { i, e ->
                val from = (i * perStage).toInt()
                val to = min(elevations.size, ((i + 1) * perStage).toInt())
                if (to <= from) e else {
                    val slice = elevations.subList(from, to)
                    var ascent = 0f; var descent = 0f
                    for (k in 1 until slice.size) {
                        val d = slice[k] - slice[k - 1]
                        if (d > 0) ascent += d else descent -= d
                    }
                    e.copy(ascentM = ascent.toInt(), descentM = descent.toInt(), elevationProfile = slice)
                }
            }
            _uiState.update { it.copy(etappen = updated) }
        }
    }

    // ─── Wetter ──────────────────────────────────────────────────────────

    private fun refreshWeather(route: CaminoRoute, track: List<LatLng>) {
        if (track.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val cached = weatherDao.get(route.id)
            val maxAge = Constants.WEATHER_CACHE_MIN * 60_000L
            val payload: WeatherForecast? = if (cached != null && System.currentTimeMillis() - cached.cachedAt < maxAge) {
                runCatching { gson.fromJson(cached.payload, WeatherForecast::class.java) }.getOrNull()
            } else {
                val start = track.first()
                val fetched = weatherApi.threeDayForecast(start.latitude, start.longitude, route.startName)
                    ?: weatherApi.current(start.latitude, start.longitude, route.startName)
                if (fetched != null) {
                    weatherDao.put(
                        WeatherCacheEntity(
                            routeId = route.id,
                            payload = gson.toJson(fetched),
                            cachedAt = System.currentTimeMillis()
                        )
                    )
                }
                fetched ?: defaultWeather(route)
            }
            _uiState.update { it.copy(weather = payload) }
        }
    }

    private fun defaultWeather(route: CaminoRoute): WeatherForecast {
        val now = System.currentTimeMillis()
        val slot = WeatherSlot(now, 18f, "Keine Wetterdaten", "01d", "🌤️")
        return WeatherForecast(route.startName, slot, listOf(slot))
    }

    // ─── Radar ────────────────────────────────────────────────────────────

    fun toggleRadar() {
        if (_uiState.value.isRadarActive) stopRadar() else startRadar()
    }

    private fun startRadar() {
        _uiState.update { it.copy(isRadarActive = true) }
        val intent = Intent(getApplication(), LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_START
        }
        getApplication<Application>().startForegroundService(intent)
        bumpStatSession()
    }

    private fun stopRadar() {
        _uiState.update { it.copy(isRadarActive = false) }
        val intent = Intent(getApplication(), LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_STOP
        }
        getApplication<Application>().startService(intent)
    }

    // ─── Settings (DataStore) ─────────────────────────────────────────────

    fun updateDisplayName(name: String) = viewModelScope.launch { settingsStore.setDisplayName(name) }
    fun updateAvatarEmoji(emoji: String) = viewModelScope.launch { settingsStore.setAvatarEmoji(emoji) }
    fun toggleAnonymous() = viewModelScope.launch {
        settingsStore.setAnonymous(!_uiState.value.settings.isAnonymous)
    }
    fun toggleLocationBlur() = viewModelScope.launch {
        settingsStore.setLocationBlur(!_uiState.value.settings.locationBlur)
    }
    fun setVisibility(v: Visibility) = viewModelScope.launch { settingsStore.setVisibility(v) }
    fun setAutoOff(min: Int) = viewModelScope.launch { settingsStore.setAutoOffMinutes(min) }

    // ─── Chat ─────────────────────────────────────────────────────────────

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val s = _uiState.value.settings
        val sender = if (s.isAnonymous) "Pilgrim" else s.displayName.ifBlank { "Pilgrim" }
        socketManager.sendChatMessage(text.trim(), s.selectedRoute, sender, null)
    }

    fun markChatRead() = _uiState.update { it.copy(chatUnread = 0) }

    fun consumeToast() = _uiState.update { it.copy(toast = null) }

    // ─── SOS ─────────────────────────────────────────────────────────────

    fun triggerSos(message: String? = null) {
        val loc = _uiState.value.myLocation ?: return
        socketManager.sendSos(loc.lat, loc.lng, message)
        _uiState.update { it.copy(toast = "🆘 SOS gesendet - Pilger in der Naehe werden benachrichtigt") }
    }

    // ─── Stats ───────────────────────────────────────────────────────────

    private fun bumpStatChat() {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = statsDao.get() ?: PilgrimStatsEntity()
            statsDao.upsert(cur.copy(chatMessagesSent = cur.chatMessagesSent + 1))
        }
    }

    private fun bumpStatSession() {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = statsDao.get() ?: PilgrimStatsEntity()
            val now = System.currentTimeMillis()
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
            val routes = (cur.routesVisited.split(',').filter { it.isNotBlank() } +
                _uiState.value.selectedRoute.id).toSet().joinToString(",")
            statsDao.upsert(
                cur.copy(
                    sessions = cur.sessions + 1,
                    firstSessionAt = cur.firstSessionAt ?: now,
                    lastSessionAt = now,
                    earlyBird = cur.earlyBird || hour < 7,
                    nightOwl = cur.nightOwl || hour >= 20,
                    routesVisited = routes
                )
            )
        }
    }

    // ─── Mappers ─────────────────────────────────────────────────────────

    private fun PoiEntity.toModel() = Poi(
        id = id,
        name = name,
        type = runCatching { PoiType.valueOf(type) }.getOrDefault(PoiType.ALBERGUE),
        lat = lat,
        lng = lng,
        description = description,
        rating = rating,
        isOpen = isOpen
    )

    private fun PilgrimStatsEntity.toModel() = PilgrimStats(
        kilometers = kilometers,
        activeDays = activeDays,
        routesVisited = routesVisited.split(',').filter { it.isNotBlank() }.toSet(),
        pilgrimsMet = pilgrimsMet,
        chatMessagesSent = chatMessagesSent,
        firstSessionAt = firstSessionAt,
        lastSessionAt = lastSessionAt,
        earlyBird = earlyBird,
        nightOwl = nightOwl,
        sessions = sessions,
        reachedFisterra = reachedFisterra
    )

    // ─── Computed ─────────────────────────────────────────────────────────

    fun nearbyPilgrimsCount(radiusKm: Double = Constants.NEARBY_RADIUS_KM): Int {
        val me = _uiState.value.myLocation ?: return _uiState.value.pilgrims.size
        return _uiState.value.pilgrims.values.count { p ->
            GeoUtils.haversineKm(me.lat, me.lng, p.lat, p.lng) <= radiusKm
        }
    }
}
