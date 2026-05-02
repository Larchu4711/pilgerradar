package com.pilgerradar.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

// ─── Pilger auf der Karte (vom Server / Demo-Modus) ──────────────────────

data class PilgerLocation(
    val socketId: String,
    val userId: String? = null,
    val displayName: String,
    val lat: Double,
    val lng: Double,
    val bearing: Float = 0f,
    val speed: Float = 0f,
    val accuracy: Float = 0f,
    val route: String = "frances",
    val updatedAt: Long = System.currentTimeMillis(),
    val isAnonymous: Boolean = true,
    val emoji: String = "🐚",      // 🐚
    val flag: String? = null,
    val progress: Float = 0f                  // 0..1 entlang Route
)

// ─── Eigene GPS-Messung ───────────────────────────────────────────────────

data class LocationUpdate(
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val bearing: Float,
    val speed: Float,
    val altitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)

// ─── Offline-Buffer fuer GPS-Punkte ─────────────────────────────────────

@Entity(tableName = "waypoints")
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val bearing: Float = 0f,
    val speed: Float = 0f,
    val timestamp: Long,
    val synced: Boolean = false
)

// ─── POI ──────────────────────────────────────────────────────────────────

data class Poi(
    val id: String,
    val name: String,
    val type: PoiType,
    val lat: Double,
    val lng: Double,
    val description: String? = null,
    val rating: Float? = null,
    val isOpen: Boolean? = null
)

enum class PoiType(val emoji: String, val label: String, val overpassFilter: String) {
    ALBERGUE("🏠", "Herberge",       "node[\"tourism\"=\"hostel\"]"),
    SHELTER ("⛺",        "Schutzhuette",  "node[\"amenity\"=\"shelter\"]"),
    CAFE    ("☕",        "Cafe / Bar",    "node[\"amenity\"=\"cafe\"]"),
    WATER   ("💧",  "Brunnen",       "node[\"amenity\"=\"drinking_water\"]"),
    PHARMACY("💊",  "Apotheke",      "node[\"amenity\"=\"pharmacy\"]"),
    CHURCH  ("⛪",        "Kirche",        "node[\"historic\"=\"wayside_cross\"]"),
    HOSPITAL("🏥",  "Krankenhaus",   "node[\"amenity\"=\"hospital\"]"),
    VIEWPOINT("🏔", "Aussicht",      "node[\"tourism\"=\"viewpoint\"]");

    val key: String get() = name.lowercase()
}

// ─── Camino-Route ─────────────────────────────────────────────────────────

data class CaminoRoute(
    val id: String,
    val nameDE: String,
    val nameES: String,
    val lengthKm: Int,
    val emoji: String,
    val color: String,
    val gpxAsset: String,
    val startName: String,
    val endName: String
)

object CaminoRoutes {
    val all = listOf(
        CaminoRoute("frances",   "Camino Frances",    "Camino Frances",    800,  "⭐",            "#E8B84B", "gpx/frances.gpx",   "Saint-Jean-Pied-de-Port", "Santiago de Compostela"),
        CaminoRoute("portugues", "Camino Portugues",  "Camino Portugues",  240,  "🌊",      "#4A7C28", "gpx/portugues.gpx", "Porto",                   "Santiago de Compostela"),
        CaminoRoute("norte",     "Camino del Norte",  "Camino del Norte",  825,  "🌊",      "#1A6B9A", "gpx/norte.gpx",     "Irun",                    "Santiago de Compostela"),
        CaminoRoute("primitivo", "Camino Primitivo",  "Camino Primitivo",  320,  "🌲",      "#5C3317", "gpx/primitivo.gpx", "Oviedo",                  "Santiago de Compostela"),
        CaminoRoute("plata",     "Via de la Plata",   "Via de la Plata",   1000, "🏺",      "#C44536", "gpx/plata.gpx",     "Sevilla",                 "Santiago de Compostela"),
        CaminoRoute("ingles",    "Camino Ingles",     "Camino Ingles",     120,  "⛵",            "#6A4C9C", "gpx/ingles.gpx",    "Ferrol",                  "Santiago de Compostela"),
        CaminoRoute("fisterra",  "Weg nach Fisterra", "Camino a Fisterra", 90,   "🌅",      "#C8952A", "gpx/fisterra.gpx",  "Santiago de Compostela",  "Cabo Fisterra"),
    )

    fun byId(id: String): CaminoRoute = all.find { it.id == id } ?: all.first()
}

// ─── App-Einstellungen ────────────────────────────────────────────────────

data class RadarSettings(
    val isRadarActive: Boolean = false,
    val isAnonymous: Boolean = true,
    val displayName: String = "Pilgrim",
    val avatarEmoji: String = "🐚",
    val locationBlur: Boolean = true,
    val visibility: Visibility = Visibility.ALL,
    val selectedRoute: String = "frances",
    val autoOffMinutes: Int = 120,
    val poiFilters: Set<String> = setOf("ALBERGUE", "WATER", "CAFE", "PHARMACY")
)

enum class Visibility(val label: String) {
    ALL("Fuer alle sichtbar"),
    FOLLOWERS("Nur Follower"),
    GROUP("Nur meine Gruppe"),
    PRIVATE("Komplett privat")
}

// ─── Verbindungsstatus ─────────────────────────────────────────────────────

enum class ConnectionState { CONNECTED, DISCONNECTED, DEMO, CONNECTING }

// ─── Chat ─────────────────────────────────────────────────────────────────

data class ChatMessage(
    val id: String,
    val text: String,
    val sender: String,
    val flag: String? = null,
    val route: String,
    val timestamp: Long,
    val isOwn: Boolean,
    val lat: Double? = null,
    val lng: Double? = null
)

// ─── Etappen / Wetter ─────────────────────────────────────────────────────

data class Etappe(
    val index: Int,
    val from: String,
    val to: String,
    val distanceKm: Double,
    val ascentM: Int,
    val descentM: Int,
    val recommendedAlbergues: List<String> = emptyList(),
    val elevationProfile: List<Float> = emptyList()
)

data class WeatherForecast(
    val location: String,
    val current: WeatherSlot,
    val daily: List<WeatherSlot> = emptyList()
)

data class WeatherSlot(
    val timestamp: Long,
    val tempC: Float,
    val description: String,
    val iconCode: String,
    val emoji: String,
    val windKmh: Float = 0f,
    val rainMm: Float = 0f
) {
    companion object {
        fun emojiFor(iconCode: String): String = when (iconCode) {
            "01d" -> "☀️"
            "01n" -> "🌙"
            "02d", "02n" -> "🌤️"
            "03d", "03n", "04d", "04n" -> "☁️"
            "09d", "09n" -> "🌧️"
            "10d", "10n" -> "🌦️"
            "11d", "11n" -> "⛈️"
            "13d", "13n" -> "❄️"
            "50d", "50n" -> "🌫️"
            else -> "🌤️"
        }
    }
}

// ─── Pilger-Profil und Badges ─────────────────────────────────────────────

data class PilgrimStats(
    val kilometers: Double = 0.0,
    val activeDays: Int = 0,
    val routesVisited: Set<String> = emptySet(),
    val pilgrimsMet: Int = 0,
    val chatMessagesSent: Int = 0,
    val firstSessionAt: Long? = null,
    val lastSessionAt: Long? = null,
    val earlyBird: Boolean = false,
    val nightOwl: Boolean = false,
    val sessions: Int = 0,
    val reachedFisterra: Boolean = false
)

data class Badge(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val achieved: Boolean
)

object Badges {
    fun evaluate(stats: PilgrimStats): List<Badge> = listOf(
        Badge("first_step",  "Erster Schritt",  "Erste Radar-Session gestartet", "👣", stats.sessions >= 1),
        Badge("100km",       "100 km",          "Mehr als 100 km gewandert",     "🚶", stats.kilometers >= 100.0),
        Badge("buen_camino", "Buen Camino!",    "Erste Chat-Nachricht gesendet", "💬", stats.chatMessagesSent >= 1),
        Badge("social",      "Sozial",          "10 Pilger getroffen",           "🤝", stats.pilgrimsMet >= 10),
        Badge("early_bird",  "Frueher Vogel",   "Session vor 7:00 Uhr",          "🌅", stats.earlyBird),
        Badge("night_owl",   "Nacht-Pilger",    "Session nach 20:00 Uhr",        "🌛", stats.nightOwl),
        Badge("wanderer",    "Vielwanderer",    "5 oder mehr Sessions",          "🗺️", stats.sessions >= 5),
        Badge("arrival",     "Ankommen",        "Fisterra erreicht (Cabo)",      "🗿", stats.reachedFisterra),
    )
}

// ─── Demo-Pool und Chat-Phrasen (1:1 aus pilgerradar.html) ────────────────

data class PilgrimPoolEntry(val name: String, val flag: String, val lang: String)

object PilgrimPool {
    val entries = listOf(
        PilgrimPoolEntry("Ana",     "🇪🇸", "es"),
        PilgrimPoolEntry("Hans",    "🇩🇪", "de"),
        PilgrimPoolEntry("Marie",   "🇫🇷", "fr"),
        PilgrimPoolEntry("Tom",     "🇬🇧", "en"),
        PilgrimPoolEntry("Giulia",  "🇮🇹", "it"),
        PilgrimPoolEntry("Sven",    "🇸🇪", "en"),
        PilgrimPoolEntry("Joao",    "🇵🇹", "pt"),
        PilgrimPoolEntry("Klaus",   "🇩🇪", "de"),
        PilgrimPoolEntry("Sophie",  "🇫🇷", "fr"),
        PilgrimPoolEntry("Mariko",  "🇯🇵", "en"),
        PilgrimPoolEntry("Erik",    "🇩🇰", "en"),
        PilgrimPoolEntry("Carla",   "🇪🇸", "es"),
        PilgrimPoolEntry("Patrick", "🇮🇪", "en"),
        PilgrimPoolEntry("Lina",    "🇩🇪", "de"),
    )
}

object ChatPhrases {
    val byLang = mapOf(
        "de" to listOf(
            "Buen Camino! 🐚",
            "Schoene Aussicht heute morgen!",
            "Bin gerade in der naechsten Albergue angekommen.",
            "Wer hat heute Regen abbekommen?",
            "Mein Rucksack wird taeglich schwerer 😅",
            "Cafe con leche - die beste Erfindung!",
            "Bis Santiago noch ein paar Etappen..."
        ),
        "en" to listOf(
            "Buen Camino! 🐚",
            "Beautiful sunrise this morning!",
            "Anyone else stopping at Sarria tonight?",
            "My feet are killing me 😅",
            "Just had the best paella!",
            "Pilgrim mass at 19h?",
            "Need a coffee break before the next stage"
        ),
        "es" to listOf(
            "¡Buen Camino! 🐚",
            "¡Que bonito amanecer hoy!",
            "¿Alguien para tomar un cafe?",
            "Las botas me estan matando 😅",
            "La paella estaba increible",
            "¿Misa del peregrino a las 19h?"
        ),
        "fr" to listOf(
            "Buen Camino! 🐚",
            "Magnifique lever de soleil!",
            "Quelqu'un pour un cafe?",
            "Mes pieds me font mal 😅"
        ),
        "it" to listOf(
            "Buen Camino! 🐚",
            "Che bel panorama oggi!",
            "Qualcuno per un caffe?"
        ),
        "pt" to listOf(
            "Bom Caminho! 🐚",
            "Que vista linda esta manha!"
        )
    )

    fun random(lang: String): String {
        val phrases = byLang[lang] ?: byLang.getValue("en")
        return phrases.random()
    }
}

// ─── Demo-Pilger (interner State der Demo-Engine) ─────────────────────────

data class DemoPilger(
    val socketId: String,
    val pool: PilgrimPoolEntry,
    val isAnonymous: Boolean,
    val emoji: String,
    var progress: Float,                     // 0..1
    var direction: Int,                      // +1 (Richtung Santiago) oder -1
    var speedKmh: Float,
    var lat: Double,
    var lng: Double,
    var bearing: Float,
    var lastUpdatedAt: Long = System.currentTimeMillis()
)

// ─── Konstanten ───────────────────────────────────────────────────────────

object Constants {
    const val DEMO_TICK_MS = 6_000L
    const val LOCATION_UPDATE_MS = 6_000L
    const val SOS_RADIUS_KM = 5.0
    const val NEARBY_RADIUS_KM = 10.0
    const val POI_CACHE_HOURS = 24
    const val WEATHER_CACHE_MIN = 30
    const val MAX_RECONNECT_ATTEMPTS = 5
    const val CHAT_HISTORY_MAX = 100
    const val DEMO_CHAT_REPLY_MIN_MS = 4_000L
    const val DEMO_CHAT_REPLY_MAX_MS = 12_000L
    const val DEMO_PILGRIMS_MIN = 8
    const val DEMO_PILGRIMS_MAX = 14
    const val DEMO_ANON_PROBABILITY = 0.30
    const val DEMO_TOWARDS_SANTIAGO_PROBABILITY = 0.85
    const val DEMO_CHAT_TICK_PROBABILITY = 0.18
}
