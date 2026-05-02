package com.pilgerradar.data.remote

import com.pilgerradar.data.local.PoiEntity
import com.pilgerradar.data.model.CaminoRoute
import com.pilgerradar.data.model.PoiType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Overpass-API-Client (POIs entlang einer Route).
 * - Query gemaess Spezifikation Sektion 4.1.
 * - Fallback bei Fehler: leere Liste, ViewModel nutzt Room-Cache.
 */
class OverpassApi(
    private val client: OkHttpClient,
    private val endpoint: String = "https://overpass-api.de/api/interpreter"
) {

    suspend fun fetch(route: CaminoRoute, bbox: DoubleArray): List<PoiEntity> {
        val (minLat, minLng, maxLat, maxLng) = bbox
        val bboxStr = "$minLat,$minLng,$maxLat,$maxLng"
        val typeQueries = PoiType.values().joinToString("\n") { "  ${it.overpassFilter}($bboxStr);" }
        val ql = """
            [out:json][timeout:25];
            (
            $typeQueries
            );
            out body;
        """.trimIndent()

        val req = Request.Builder()
            .url(endpoint)
            .post(ql.toRequestBody("text/plain".toMediaType()))
            .header("User-Agent", "PilgerRadar/1.0 (https://pilgerradar.app)")
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                parse(body, route.id)
            }
        }.getOrDefault(emptyList())
    }

    private operator fun DoubleArray.component1() = this[0]
    private operator fun DoubleArray.component2() = this[1]
    private operator fun DoubleArray.component3() = this[2]
    private operator fun DoubleArray.component4() = this[3]

    private fun parse(json: String, routeId: String): List<PoiEntity> {
        val root = JSONObject(json)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val now = System.currentTimeMillis()
        val out = mutableListOf<PoiEntity>()
        for (i in 0 until elements.length()) {
            val n = elements.optJSONObject(i) ?: continue
            if (n.optString("type") != "node") continue
            val id = "osm-${n.optLong("id")}"
            val lat = n.optDouble("lat", Double.NaN)
            val lng = n.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lng.isNaN()) continue
            val tags = n.optJSONObject("tags") ?: JSONObject()
            val type = inferType(tags) ?: continue
            val name = tags.optString("name", type.label)
            val description = listOfNotNull(
                tags.optString("description").takeIf { it.isNotBlank() },
                tags.optString("opening_hours").takeIf { it.isNotBlank() }?.let { "Oeffnungszeiten: $it" }
            ).joinToString(" - ").ifBlank { null }
            out += PoiEntity(
                id = id,
                name = name,
                type = type.name,
                lat = lat,
                lng = lng,
                description = description,
                rating = null,
                isOpen = null,
                route = routeId,
                cachedAt = now
            )
        }
        return out.take(200)
    }

    private fun inferType(tags: JSONObject): PoiType? {
        val tourism = tags.optString("tourism")
        val amenity = tags.optString("amenity")
        val historic = tags.optString("historic")
        return when {
            tourism == "hostel"        -> PoiType.ALBERGUE
            tourism == "viewpoint"     -> PoiType.VIEWPOINT
            amenity == "shelter"       -> PoiType.SHELTER
            amenity == "drinking_water"-> PoiType.WATER
            amenity == "pharmacy"      -> PoiType.PHARMACY
            amenity == "cafe"          -> PoiType.CAFE
            amenity == "hospital"      -> PoiType.HOSPITAL
            historic == "wayside_cross"-> PoiType.CHURCH
            else -> null
        }
    }
}
