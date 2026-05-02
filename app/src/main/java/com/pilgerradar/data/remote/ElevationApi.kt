package com.pilgerradar.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng

class ElevationApi(
    private val client: OkHttpClient,
    private val endpoint: String = "https://api.open-elevation.com/api/v1/lookup"
) {

    suspend fun lookup(points: List<LatLng>): List<Float> {
        if (points.isEmpty()) return emptyList()
        val out = mutableListOf<Float>()
        points.chunked(100).forEach { batch ->
            runCatching { batchLookup(batch) }
                .getOrDefault(List(batch.size) { 0f })
                .let(out::addAll)
        }
        return out
    }

    private fun batchLookup(batch: List<LatLng>): List<Float> {
        val arr = JSONArray()
        batch.forEach { p ->
            arr.put(JSONObject().apply {
                put("latitude", p.latitude)
                put("longitude", p.longitude)
            })
        }
        val body = JSONObject().put("locations", arr).toString()
        val req = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return List(batch.size) { 0f }
            val txt = resp.body?.string() ?: return List(batch.size) { 0f }
            val root = JSONObject(txt)
            val results = root.optJSONArray("results") ?: return List(batch.size) { 0f }
            return (0 until results.length()).map {
                results.optJSONObject(it)?.optDouble("elevation", 0.0)?.toFloat() ?: 0f
            }
        }
    }
}
