package com.pilgerradar.util

import org.maplibre.android.geometry.LatLng
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {

    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(a: LatLng, b: LatLng): Double = haversineKm(a.latitude, a.longitude, b.latitude, b.longitude)

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val h = sin(dLat / 2).let { it * it } + cos(rLat1) * cos(rLat2) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(h)))
    }

    fun bearingDeg(a: LatLng, b: LatLng): Float {
        val phi1 = Math.toRadians(a.latitude)
        val phi2 = Math.toRadians(b.latitude)
        val dLambda = Math.toRadians(b.longitude - a.longitude)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = atan2(y, x) * 180.0 / PI
        return ((theta + 360.0) % 360.0).toFloat()
    }

    fun cardinal(bearing: Float): String {
        val dirs = arrayOf("N", "NO", "O", "SO", "S", "SW", "W", "NW")
        val idx = ((bearing + 22.5f) / 45f).toInt() and 7
        return dirs[idx]
    }

    /** Lineare Interpolation entlang Polyline. progress in [0,1]. */
    fun positionOnRoute(track: List<LatLng>, progress: Float): LatLng {
        if (track.isEmpty()) return LatLng(0.0, 0.0)
        if (track.size == 1 || progress <= 0f) return track.first()
        if (progress >= 1f) return track.last()

        val totalKm = totalLengthKm(track)
        var target = (progress.toDouble() * totalKm)
        var acc = 0.0
        for (i in 0 until track.size - 1) {
            val seg = haversineKm(track[i], track[i + 1])
            if (acc + seg >= target) {
                val t = if (seg <= 0.0) 0.0 else (target - acc) / seg
                return LatLng(
                    track[i].latitude  + (track[i + 1].latitude  - track[i].latitude)  * t,
                    track[i].longitude + (track[i + 1].longitude - track[i].longitude) * t
                )
            }
            acc += seg
        }
        return track.last()
    }

    fun totalLengthKm(track: List<LatLng>): Double {
        if (track.size < 2) return 0.0
        var sum = 0.0
        for (i in 0 until track.size - 1) sum += haversineKm(track[i], track[i + 1])
        return sum
    }

    /** 0..1 — naehester Punkt auf der Polyline zur gegebenen Position. */
    fun progressOf(track: List<LatLng>, p: LatLng): Float {
        if (track.size < 2) return 0f
        var bestIndex = 0
        var bestDist = Double.MAX_VALUE
        for (i in track.indices) {
            val d = haversineKm(track[i], p)
            if (d < bestDist) { bestDist = d; bestIndex = i }
        }
        val total = totalLengthKm(track)
        if (total <= 0.0) return 0f
        var travelled = 0.0
        for (i in 0 until bestIndex) travelled += haversineKm(track[i], track[i + 1])
        return (travelled / total).coerceIn(0.0, 1.0).toFloat()
    }

    fun blur(value: Double): Double = round(value * 200.0) / 200.0

    fun bbox(track: List<LatLng>, paddingDeg: Double = 0.2): DoubleArray {
        var minLat =  90.0; var maxLat = -90.0
        var minLng = 180.0; var maxLng = -180.0
        for (p in track) {
            minLat = min(minLat, p.latitude);  maxLat = max(maxLat, p.latitude)
            minLng = min(minLng, p.longitude); maxLng = max(maxLng, p.longitude)
        }
        return doubleArrayOf(minLat - paddingDeg, minLng - paddingDeg, maxLat + paddingDeg, maxLng + paddingDeg)
    }

    fun sampleEvery(track: List<LatLng>, stepKm: Double): List<LatLng> {
        if (track.size < 2) return track
        val total = totalLengthKm(track)
        if (total <= 0) return track
        val n = (total / stepKm).toInt().coerceAtLeast(1)
        return (0..n).map { i -> positionOnRoute(track, i.toFloat() / n) }
    }
}
