package com.pilgerradar.map

import android.content.Context
import android.util.Log
import android.util.Xml
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import org.xmlpull.v1.XmlPullParser
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GpxParser"

@Singleton
class GpxParser @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Direkt aus einem Asset-Pfad laden (z. B. "gpx/frances.gpx"). */
    suspend fun loadFromAssets(assetPath: String): List<LatLng> = withContext(Dispatchers.IO) {
        cache[assetPath]?.let { return@withContext it }
        return@withContext try {
            val coords = context.assets.open(assetPath).use { stream -> parseGpx(stream) }
            Log.d(TAG, "GPX geladen: $assetPath → ${coords.size} Punkte")
            cache[assetPath] = coords
            coords
        } catch (e: Exception) {
            Log.w(TAG, "GPX nicht gefunden: $assetPath ($e)")
            emptyList()
        }
    }

    // Cache: routeId → Koordinatenliste
    private val cache = mutableMapOf<String, List<LatLng>>()

    /**
     * Lädt GPX-Datei aus assets/gpx/<routeId>.gpx und gibt Koordinaten zurück.
     * Ergebnis wird gecacht. Gibt leere Liste zurück wenn Datei nicht vorhanden.
     */
    suspend fun loadRoute(routeId: String): List<LatLng> = withContext(Dispatchers.IO) {
        cache[routeId]?.let { return@withContext it }

        val assetPath = "gpx/$routeId.gpx"
        return@withContext try {
            val coords = context.assets.open(assetPath).use { stream ->
                parseGpx(stream)
            }
            Log.d(TAG, "GPX geladen: $routeId → ${coords.size} Punkte")
            cache[routeId] = coords
            coords
        } catch (e: Exception) {
            Log.w(TAG, "GPX nicht gefunden: $assetPath – Route-Overlay übersprungen")
            emptyList()
        }
    }

    /** Sehr schlanker GPX-Parser – liest nur <trkpt> und <wpt> Knoten */
    private fun parseGpx(stream: java.io.InputStream): List<LatLng> {
        val result = mutableListOf<LatLng>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(stream, null)
        }

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "trkpt", "wpt", "rtept" -> {
                        val lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                        val lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                        if (lat != null && lon != null) {
                            result += LatLng(lat, lon)
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        // Downsampling: Bei sehr langen Routen (~800km) zu viele Punkte
        // → jeden n-ten Punkt behalten um Rendering-Performance zu sichern
        return if (result.size > 2000) {
            val step = result.size / 2000
            result.filterIndexed { i, _ -> i % step == 0 }
        } else result
    }
}
