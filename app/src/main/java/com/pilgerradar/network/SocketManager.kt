package com.pilgerradar.network

import android.util.Log
import com.google.gson.Gson
import com.pilgerradar.BuildConfig
import com.pilgerradar.data.model.ChatMessage
import com.pilgerradar.data.model.ChatPhrases
import com.pilgerradar.data.model.ConnectionState
import com.pilgerradar.data.model.Constants
import com.pilgerradar.data.model.DemoPilger
import com.pilgerradar.data.model.LocationUpdate
import com.pilgerradar.data.model.PilgerLocation
import com.pilgerradar.data.model.PilgrimPool
import com.pilgerradar.data.model.RadarSettings
import com.pilgerradar.util.GeoUtils
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import java.net.URISyntaxException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "SocketManager"

// Server -> Client
private const val EVENT_PILGRIM_SNAPSHOT = "pilgrim:snapshot"
private const val EVENT_PILGRIM_UPDATE   = "pilgrim:update"
private const val EVENT_PILGRIM_LEFT     = "pilgrim:left"
private const val EVENT_PILGRIM_COUNT    = "pilgrim:count"
private const val EVENT_CHAT_BROADCAST   = "chat:broadcast"
private const val EVENT_SOS_NEARBY       = "sos:nearby"

// Backwards-kompatibel zum alten Server-Skeleton
private const val EVENT_LEGACY_SNAPSHOT  = "radar:snapshot"
private const val EVENT_LEGACY_JOINED    = "pilgrim:joined"
private const val EVENT_LEGACY_MOVED     = "pilgrim:moved"
private const val EVENT_LEGACY_CHAT      = "chat:message"

// Client -> Server
private const val EMIT_RADAR_JOIN        = "radar:join"
private const val EMIT_RADAR_LEAVE       = "radar:leave"
private const val EMIT_LOCATION_UPDATE   = "location:update"
private const val EMIT_CHAT_SEND         = "chat:send"
private const val EMIT_SOS_TRIGGER       = "sos:trigger"

sealed class SocketEvent {
    data class PilgerUpdate(val pilgrim: PilgerLocation) : SocketEvent()
    data class PilgerLeft(val socketId: String) : SocketEvent()
    data class Snapshot(val pilgrims: List<PilgerLocation>) : SocketEvent()
    data class NewChatMessage(val message: ChatMessage) : SocketEvent()
    data class PilgrimCount(val countsByRoute: Map<String, Int>) : SocketEvent()
    data class SosAlert(val lat: Double, val lng: Double, val message: String, val sender: String) : SocketEvent()
    data object ConnectedReal : SocketEvent()
    data object Connecting : SocketEvent()
    data object Disconnected : SocketEvent()
    data object DemoStarted : SocketEvent()
    data class Error(val message: String) : SocketEvent()
}

@Singleton
class SocketManager @Inject constructor(
    private val gson: Gson
) {
    private var socket: Socket? = null
    private var reconnectAttempts = 0
    private var demoJob: Job? = null
    private var simulatedPilgrims: MutableMap<String, DemoPilger> = mutableMapOf()
    private var demoTrack: List<LatLng> = emptyList()
    private var demoRouteId: String = "frances"
    private var demoSelfName: String = "Pilgrim"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _pilgrimCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val pilgrimCounts: StateFlow<Map<String, Int>> = _pilgrimCounts.asStateFlow()

    private val _events = Channel<SocketEvent>(capacity = Channel.UNLIMITED)
    val events: Flow<SocketEvent> = _events.receiveAsFlow()

    // ─── Verbindung ────────────────────────────────────────────────────────

    fun connect() {
        if (socket?.connected() == true) return
        if (_connectionState.value == ConnectionState.CONNECTING) return
        _connectionState.value = ConnectionState.CONNECTING
        _events.trySend(SocketEvent.Connecting)
        try {
            val opts = IO.Options.builder()
                .setReconnection(false)                  // wir steuern Reconnect selber
                .setTransports(arrayOf("websocket", "polling"))
                .setTimeout(10_000)
                .build()
            socket = IO.socket(BuildConfig.SOCKET_URL, opts).apply {
                on(Socket.EVENT_CONNECT)        { onConnected() }
                on(Socket.EVENT_DISCONNECT)     { onDisconnected() }
                on(Socket.EVENT_CONNECT_ERROR)  { args -> onConnectError(args) }

                on(EVENT_PILGRIM_SNAPSHOT)      { args -> onSnapshot(args) }
                on(EVENT_LEGACY_SNAPSHOT)       { args -> onSnapshot(args) }
                on(EVENT_PILGRIM_UPDATE)        { args -> onPilgrimUpdate(args) }
                on(EVENT_LEGACY_JOINED)         { args -> onPilgrimUpdate(args) }
                on(EVENT_LEGACY_MOVED)          { args -> onPilgrimUpdate(args) }
                on(EVENT_PILGRIM_LEFT)          { args -> onPilgrimLeft(args) }
                on(EVENT_PILGRIM_COUNT)         { args -> onPilgrimCount(args) }
                on(EVENT_CHAT_BROADCAST)        { args -> onChatMessage(args) }
                on(EVENT_LEGACY_CHAT)           { args -> onChatMessage(args) }
                on(EVENT_SOS_NEARBY)            { args -> onSosNearby(args) }

                connect()
            }
        } catch (e: URISyntaxException) {
            Log.e(TAG, "Invalid SOCKET_URL=${BuildConfig.SOCKET_URL}: ${e.message}")
            startDemo("Server-URL ungueltig")
        } catch (e: Exception) {
            Log.e(TAG, "Connect failed: ${e.message}")
            scheduleReconnectOrDemo()
        }
    }

    fun disconnect() {
        socket?.off()
        socket?.disconnect()
        socket = null
        stopDemo()
        _connectionState.value = ConnectionState.DISCONNECTED
        _events.trySend(SocketEvent.Disconnected)
    }

    private fun onConnected() {
        Log.i(TAG, "Socket connected")
        reconnectAttempts = 0
        stopDemo()
        _connectionState.value = ConnectionState.CONNECTED
        _events.trySend(SocketEvent.ConnectedReal)
    }

    private fun onDisconnected() {
        Log.w(TAG, "Socket disconnected")
        _connectionState.value = ConnectionState.DISCONNECTED
        _events.trySend(SocketEvent.Disconnected)
        scheduleReconnectOrDemo()
    }

    private fun onConnectError(args: Array<Any>) {
        val msg = args.firstOrNull()?.toString() ?: "unbekannter Fehler"
        Log.w(TAG, "Connect error: $msg")
        _events.trySend(SocketEvent.Error(msg))
        scheduleReconnectOrDemo()
    }

    private fun scheduleReconnectOrDemo() {
        if (reconnectAttempts >= Constants.MAX_RECONNECT_ATTEMPTS) {
            startDemo("Backend nicht erreichbar nach ${Constants.MAX_RECONNECT_ATTEMPTS} Versuchen")
            return
        }
        reconnectAttempts++
        val delayMs = minOf(30_000L, 1_000L * (1L shl reconnectAttempts))
        Log.d(TAG, "Reconnect attempt $reconnectAttempts in ${delayMs}ms")
        scope.launch {
            delay(delayMs)
            if (_connectionState.value != ConnectionState.CONNECTED) {
                connect()
            }
        }
    }

    // ─── Sende-API ─────────────────────────────────────────────────────────

    fun joinRadar(settings: RadarSettings) {
        val payload = JSONObject().apply {
            put("route", settings.selectedRoute)
            put("displayName", if (settings.isAnonymous) "Pilgrim" else settings.displayName)
            put("isAnonymous", settings.isAnonymous)
            put("emoji", settings.avatarEmoji)
            put("blur", settings.locationBlur)
        }
        if (_connectionState.value == ConnectionState.CONNECTED) {
            socket?.emit(EMIT_RADAR_JOIN, payload)
        }
        demoSelfName = if (settings.isAnonymous) "Pilgrim" else settings.displayName.ifBlank { "Pilgrim" }
    }

    fun leaveRadar() {
        if (_connectionState.value == ConnectionState.CONNECTED) socket?.emit(EMIT_RADAR_LEAVE)
    }

    fun sendLocationUpdate(location: LocationUpdate, settings: RadarSettings) {
        if (_connectionState.value != ConnectionState.CONNECTED) return
        if (!settings.isRadarActive) return
        val payload = JSONObject().apply {
            put("lat", location.lat)
            put("lng", location.lng)
            put("bearing", location.bearing)
            put("speed", location.speed)
            put("accuracy", location.accuracy)
            put("blur", settings.locationBlur)
        }
        socket?.emit(EMIT_LOCATION_UPDATE, payload)
    }

    fun sendChatMessage(text: String, route: String, sender: String, flag: String?) {
        if (_connectionState.value == ConnectionState.CONNECTED) {
            val payload = JSONObject().apply {
                put("text", text)
                put("route", route)
            }
            socket?.emit(EMIT_CHAT_SEND, payload)
        }
        // Lokale Sofort-Anzeige — bei Demo-Modus die einzige Quelle, im Live-Modus harmlos doppelter ID
        val msg = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = text,
            sender = sender,
            flag = flag,
            route = route,
            timestamp = System.currentTimeMillis(),
            isOwn = true
        )
        _events.trySend(SocketEvent.NewChatMessage(msg))

        // Demo-Reply
        if (_connectionState.value == ConnectionState.DEMO) {
            scope.launch {
                delay(Random.nextLong(Constants.DEMO_CHAT_REPLY_MIN_MS, Constants.DEMO_CHAT_REPLY_MAX_MS))
                val pool = simulatedPilgrims.values.toList()
                if (pool.isNotEmpty()) {
                    val sim = pool.random()
                    val reply = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        text = ChatPhrases.random(sim.pool.lang),
                        sender = "${sim.pool.name} ${sim.pool.flag}",
                        flag = sim.pool.flag,
                        route = route,
                        timestamp = System.currentTimeMillis(),
                        isOwn = false
                    )
                    _events.trySend(SocketEvent.NewChatMessage(reply))
                }
            }
        }
    }

    fun sendSos(lat: Double, lng: Double, message: String?) {
        if (_connectionState.value == ConnectionState.CONNECTED) {
            val payload = JSONObject().apply {
                put("lat", lat)
                put("lng", lng)
                put("message", message ?: "Notruf")
            }
            socket?.emit(EMIT_SOS_TRIGGER, payload)
        }
    }

    // ─── Empfangs-Handler ─────────────────────────────────────────────────

    private fun onSnapshot(args: Array<Any>) {
        try {
            val arr = args.firstOrNull() as? JSONArray ?: return
            val list = (0 until arr.length()).mapNotNull { i -> parsePilgrim(arr.optJSONObject(i) ?: return@mapNotNull null) }
            _events.trySend(SocketEvent.Snapshot(list))
        } catch (e: Exception) {
            Log.e(TAG, "snapshot parse: ${e.message}")
        }
    }

    private fun onPilgrimUpdate(args: Array<Any>) {
        val obj = args.firstOrNull() as? JSONObject ?: return
        val pilgrim = parsePilgrim(obj) ?: return
        _events.trySend(SocketEvent.PilgerUpdate(pilgrim))
    }

    private fun onPilgrimLeft(args: Array<Any>) {
        val sid = when (val a = args.firstOrNull()) {
            is JSONObject -> a.optString("socketId")
            is String     -> a
            else          -> a?.toString()
        } ?: return
        _events.trySend(SocketEvent.PilgerLeft(sid))
    }

    private fun onPilgrimCount(args: Array<Any>) {
        val obj = args.firstOrNull() as? JSONObject ?: return
        val map = mutableMapOf<String, Int>()
        obj.keys().forEach { key -> map[key] = obj.optInt(key) }
        _pilgrimCounts.value = map
        _events.trySend(SocketEvent.PilgrimCount(map))
    }

    private fun onChatMessage(args: Array<Any>) {
        val obj = args.firstOrNull() as? JSONObject ?: return
        val msg = ChatMessage(
            id = obj.optString("id", UUID.randomUUID().toString()),
            text = obj.optString("text"),
            sender = obj.optString("sender", obj.optString("senderName", "Pilgrim")),
            flag = obj.optString("flag").ifBlank { null },
            route = obj.optString("route", demoRouteId),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            isOwn = false
        )
        _events.trySend(SocketEvent.NewChatMessage(msg))
    }

    private fun onSosNearby(args: Array<Any>) {
        val obj = args.firstOrNull() as? JSONObject ?: return
        _events.trySend(
            SocketEvent.SosAlert(
                lat = obj.optDouble("lat"),
                lng = obj.optDouble("lng"),
                message = obj.optString("message", "Notruf"),
                sender = obj.optString("senderName", "Pilgrim")
            )
        )
    }

    private fun parsePilgrim(json: JSONObject): PilgerLocation? {
        val sid = json.optString("socketId").ifBlank { return null }
        return PilgerLocation(
            socketId = sid,
            userId = json.optString("userId").ifBlank { null },
            displayName = json.optString("displayName", "Pilgrim"),
            lat = json.optDouble("lat"),
            lng = json.optDouble("lng"),
            bearing = json.optDouble("bearing", 0.0).toFloat(),
            speed = json.optDouble("speed", 0.0).toFloat(),
            accuracy = json.optDouble("accuracy", 0.0).toFloat(),
            route = json.optString("route", "frances"),
            updatedAt = json.optLong("updatedAt", System.currentTimeMillis()),
            isAnonymous = json.optBoolean("isAnonymous", true),
            emoji = json.optString("emoji", "🐚"),
            flag = json.optString("flag").ifBlank { null },
            progress = json.optDouble("progress", 0.0).toFloat()
        )
    }

    // ─── Demo-Engine ──────────────────────────────────────────────────────

    fun configureDemoTrack(routeId: String, track: List<LatLng>) {
        demoRouteId = routeId
        demoTrack = track
        if (_connectionState.value == ConnectionState.DEMO) {
            simulatedPilgrims.clear()
            spawnSimulatedPilgrims()
        }
    }

    fun startDemo(reason: String? = null) {
        stopDemo()
        if (demoTrack.isEmpty()) {
            Log.w(TAG, "startDemo aborted: no track configured")
            return
        }
        Log.i(TAG, "Demo-Modus aktiviert: ${reason ?: "manuell"}")
        _connectionState.value = ConnectionState.DEMO
        _events.trySend(SocketEvent.DemoStarted)
        spawnSimulatedPilgrims()
        _events.trySend(SocketEvent.Snapshot(simulatedPilgrims.values.map { it.toPilgerLocation() }))
        demoJob = scope.launch {
            while (isActive) {
                delay(Constants.DEMO_TICK_MS)
                tickSimulation()
            }
        }
    }

    private fun stopDemo() {
        demoJob?.cancel()
        demoJob = null
        if (simulatedPilgrims.isNotEmpty()) {
            simulatedPilgrims.keys.toList().forEach { _events.trySend(SocketEvent.PilgerLeft(it)) }
            simulatedPilgrims.clear()
        }
    }

    private fun spawnSimulatedPilgrims() {
        if (demoTrack.size < 2) return
        val count = Random.nextInt(Constants.DEMO_PILGRIMS_MIN, Constants.DEMO_PILGRIMS_MAX + 1)
        val pool = PilgrimPool.entries.shuffled().take(count)
        pool.forEachIndexed { idx, p ->
            val isAnon = Random.nextDouble() < Constants.DEMO_ANON_PROBABILITY
            val direction = if (Random.nextDouble() < Constants.DEMO_TOWARDS_SANTIAGO_PROBABILITY) +1 else -1
            val isResting = Random.nextDouble() < 0.30
            val speed = if (isResting) 0f else Random.nextDouble(3.0, 5.0).toFloat()
            val progress = Random.nextFloat()
            val pos = GeoUtils.positionOnRoute(demoTrack, progress)
            val sid = "demo-${System.currentTimeMillis()}-${idx}"
            simulatedPilgrims[sid] = DemoPilger(
                socketId = sid,
                pool = p,
                isAnonymous = isAnon,
                emoji = if (isAnon) "🐚" else p.flag,
                progress = progress,
                direction = direction,
                speedKmh = speed,
                lat = pos.latitude,
                lng = pos.longitude,
                bearing = 0f
            )
        }
    }

    private fun tickSimulation() {
        if (demoTrack.size < 2) return
        val totalKm = GeoUtils.totalLengthKm(demoTrack).coerceAtLeast(1.0)
        for (sim in simulatedPilgrims.values) {
            val deltaKm = sim.speedKmh * (Constants.DEMO_TICK_MS / 3_600_000.0)
            sim.progress = (sim.progress + (sim.direction * deltaKm / totalKm).toFloat()).let {
                when {
                    it < 0f -> { sim.direction = +1; -it }
                    it > 1f -> { sim.direction = -1; 2f - it }
                    else    -> it
                }
            }
            val newPos = GeoUtils.positionOnRoute(demoTrack, sim.progress)
            val phi1 = Math.toRadians(sim.lat); val phi2 = Math.toRadians(newPos.latitude)
            val dLambda = Math.toRadians(newPos.longitude - sim.lng)
            val y = sin(dLambda) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
            sim.bearing = ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
            sim.lat = newPos.latitude
            sim.lng = newPos.longitude
            sim.lastUpdatedAt = System.currentTimeMillis()
            _events.trySend(SocketEvent.PilgerUpdate(sim.toPilgerLocation()))
        }
        if (Random.nextDouble() < Constants.DEMO_CHAT_TICK_PROBABILITY && simulatedPilgrims.isNotEmpty()) {
            val sender = simulatedPilgrims.values.random()
            val text = ChatPhrases.random(sender.pool.lang)
            val msg = ChatMessage(
                id = UUID.randomUUID().toString(),
                text = text,
                sender = "${sender.pool.name} ${sender.pool.flag}",
                flag = sender.pool.flag,
                route = demoRouteId,
                timestamp = System.currentTimeMillis(),
                isOwn = false
            )
            _events.trySend(SocketEvent.NewChatMessage(msg))
        }
        // Pilger-Counts in Demo-Modus
        _pilgrimCounts.value = mapOf(demoRouteId to simulatedPilgrims.size)
        _events.trySend(SocketEvent.PilgrimCount(_pilgrimCounts.value))
    }

    private fun DemoPilger.toPilgerLocation() = PilgerLocation(
        socketId = socketId,
        userId = null,
        displayName = if (isAnonymous) "Pilgrim" else pool.name,
        lat = lat,
        lng = lng,
        bearing = bearing,
        speed = speedKmh,
        accuracy = 0f,
        route = demoRouteId,
        updatedAt = lastUpdatedAt,
        isAnonymous = isAnonymous,
        emoji = if (isAnonymous) "🐚" else pool.flag,
        flag = pool.flag,
        progress = progress
    )

    fun shutdown() {
        scope.cancel()
        disconnect()
    }
}
