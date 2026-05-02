package com.pilgerradar.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.pilgerradar.data.model.CaminoRoute
import com.pilgerradar.data.model.PilgerLocation
import com.pilgerradar.data.model.Poi
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.*
import org.maplibre.android.style.layers.*
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "PilgerMapManager"

// ─── Source & Layer IDs ──────────────────────────────────────────────────────

private const val SOURCE_PILGRIMS        = "source-pilgrims"
private const val SOURCE_OWN_POSITION    = "source-own-position"
private const val SOURCE_ROUTE           = "source-route"

private const val LAYER_ROUTE_LINE       = "layer-route-line"
private const val LAYER_ROUTE_BORDER     = "layer-route-border"
private const val LAYER_PILGRIM_SHADOW   = "layer-pilgrim-shadow"
private const val LAYER_PILGRIM_CIRCLE   = "layer-pilgrim-circle"
private const val LAYER_PILGRIM_ICON     = "layer-pilgrim-icon"
private const val LAYER_PILGRIM_LABEL    = "layer-pilgrim-label"
private const val LAYER_OWN_PULSE        = "layer-own-pulse"
private const val LAYER_OWN_DOT          = "layer-own-dot"

private const val ICON_PILGRIM           = "icon-pilgrim-shell"
private const val ICON_PILGRIM_ANON      = "icon-pilgrim-anon"

// GeoJSON feature properties
private const val PROP_NAME              = "displayName"
private const val PROP_SOCKET_ID         = "socketId"
private const val PROP_BEARING           = "bearing"
private const val PROP_SPEED             = "speed"
private const val PROP_IS_ANON           = "isAnonymous"
private const val PROP_ROUTE             = "route"
private const val PROP_UPDATED_AT        = "updatedAt"

/**
 * Verwaltet alle MapLibre-Ebenen für PilgerRadar:
 *  - Camino-Routen-Overlay (LineLayer)
 *  - Pilgerpins (CircleLayer + SymbolLayer)
 *  - Eigene Position mit Pulsring
 *  - Tap-Interaktion
 */
class PilgerMapManager(
    private val context: Context,
    private val map: MapLibreMap,
    private val style: Style,
    private val onPilgrimTapped: (PilgerLocation) -> Unit
) {
    // ─── Icons registrieren ───────────────────────────────────────────────

    init {
        registerIcons()
        addRoutePlaceholder()
        addPilgrimLayers()
        addOwnPositionLayers()
        setupTapListener()
        Log.d(TAG, "PilgerMapManager initialisiert")
    }

    private fun registerIcons() {
        // Named pilgrim shell icon
        style.addImage(ICON_PILGRIM,      createShellBitmap(namedColor = 0xFFC8952A.toInt()))
        // Anonymous pilgrim icon (greyed out)
        style.addImage(ICON_PILGRIM_ANON, createShellBitmap(namedColor = 0xFF8B7355.toInt()))
    }

    // ─── Route Overlay ────────────────────────────────────────────────────

    private fun addRoutePlaceholder() {
        // Leere GeoJSON-Source – wird mit updateRoute() befüllt
        style.addSource(
            GeoJsonSource(SOURCE_ROUTE, GeoJsonOptions().withLineMetrics(true))
        )

        // Randlinie (dunkler) – darunter
        style.addLayerBelow(
            LineLayer(LAYER_ROUTE_BORDER, SOURCE_ROUTE).withProperties(
                PropertyFactory.lineColor("#7A4A10"),
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            ),
            "road-label"   // unterhalb von Straßenbeschriftungen
        )

        // Hauptlinie (Gold)
        style.addLayerAbove(
            LineLayer(LAYER_ROUTE_LINE, SOURCE_ROUTE).withProperties(
                PropertyFactory.lineColor("#E8B84B"),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineOpacity(0.85f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineDasharray(arrayOf(1f, 0f))  // durchgezogen
            ),
            LAYER_ROUTE_BORDER
        )
    }

    /** Aktualisiert den Routen-Overlay mit GPX-Koordinaten */
    fun updateRoute(route: CaminoRoute, coordinates: List<LatLng>) {
        if (coordinates.isEmpty()) return
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_ROUTE) ?: return

        val coords = JSONArray().apply {
            coordinates.forEach { put(JSONArray().put(it.longitude).put(it.latitude)) }
        }
        val geoJson = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", JSONArray().put(
                JSONObject().apply {
                    put("type", "Feature")
                    put("geometry", JSONObject().apply {
                        put("type", "LineString")
                        put("coordinates", coords)
                    })
                    put("properties", JSONObject().put("route", route.id))
                }
            ))
        }
        source.setGeoJson(geoJson.toString())

        // Linienstil an Route anpassen
        style.getLayerAs<LineLayer>(LAYER_ROUTE_LINE)
            ?.setProperties(PropertyFactory.lineColor(route.color))
    }

    // ─── Pilgrim Layers ───────────────────────────────────────────────────

    private fun addPilgrimLayers() {
        val source = GeoJsonSource(
            SOURCE_PILGRIMS,
            GeoJsonOptions().withCluster(false)
        )
        style.addSource(source)

        // 1) Schatten (weicher Kreis hinter dem Pin)
        style.addLayer(
            CircleLayer(LAYER_PILGRIM_SHADOW, SOURCE_PILGRIMS).withProperties(
                PropertyFactory.circleRadius(18f),
                PropertyFactory.circleColor("#000000"),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleTranslate(arrayOf(2f, 3f)),
                PropertyFactory.circleBlur(1.2f)
            )
        )

        // 2) Hauptkreis (Gold für Named, Grau für Anonym)
        style.addLayerAbove(
            CircleLayer(LAYER_PILGRIM_CIRCLE, SOURCE_PILGRIMS).withProperties(
                PropertyFactory.circleRadius(13f),
                PropertyFactory.circleColor(
                    switchCase(
                        toBool(get(PROP_IS_ANON)), literal("#8B7355"),
                        literal("#C8952A")
                    )
                ),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
            ),
            LAYER_PILGRIM_SHADOW
        )

        // 3) Shell-Icon über dem Kreis
        style.addLayerAbove(
            SymbolLayer(LAYER_PILGRIM_ICON, SOURCE_PILGRIMS).withProperties(
                PropertyFactory.iconImage(
                    switchCase(
                        toBool(get(PROP_IS_ANON)), literal(ICON_PILGRIM_ANON),
                        literal(ICON_PILGRIM)
                    )
                ),
                PropertyFactory.iconSize(0.7f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(false),
                PropertyFactory.iconRotate(get(PROP_BEARING)),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP)
            ),
            LAYER_PILGRIM_CIRCLE
        )

        // 4) Name-Label unter dem Pin
        style.addLayerAbove(
            SymbolLayer(LAYER_PILGRIM_LABEL, SOURCE_PILGRIMS).withProperties(
                PropertyFactory.textField(get(PROP_NAME)),
                PropertyFactory.textSize(11f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textHaloColor("#3D2B0F"),
                PropertyFactory.textHaloWidth(1.5f),
                PropertyFactory.textOffset(arrayOf(0f, 2.2f)),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textAllowOverlap(false),
                PropertyFactory.textIgnorePlacement(false),
                PropertyFactory.textFont(arrayOf("Open Sans Semibold", "Arial Unicode MS Bold")),
                // Anonym → kein Label
                PropertyFactory.textOpacity(
                    switchCase(toBool(get(PROP_IS_ANON)), literal(0f), literal(1f))
                )
            ),
            LAYER_PILGRIM_ICON
        )
    }

    // ─── Eigene Position ──────────────────────────────────────────────────

    private fun addOwnPositionLayers() {
        val emptyFeature = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", JSONArray())
        }
        style.addSource(GeoJsonSource(SOURCE_OWN_POSITION, emptyFeature.toString()))

        // Pulsring (größerer, halbtransparenter Kreis)
        style.addLayerAbove(
            CircleLayer(LAYER_OWN_PULSE, SOURCE_OWN_POSITION).withProperties(
                PropertyFactory.circleRadius(22f),
                PropertyFactory.circleColor("#4A7C28"),
                PropertyFactory.circleOpacity(0.25f),
                PropertyFactory.circleStrokeWidth(1.5f),
                PropertyFactory.circleStrokeColor("#4A7C28"),
                PropertyFactory.circleStrokeOpacity(0.5f)
            ),
            LAYER_PILGRIM_SHADOW
        )

        // Eigener Punkt (Grün, gefüllt)
        style.addLayerAbove(
            CircleLayer(LAYER_OWN_DOT, SOURCE_OWN_POSITION).withProperties(
                PropertyFactory.circleRadius(10f),
                PropertyFactory.circleColor("#2D5016"),
                PropertyFactory.circleStrokeWidth(3f),
                PropertyFactory.circleStrokeColor("#FFFFFF")
            ),
            LAYER_OWN_PULSE
        )
    }

    // ─── Public Update-Methoden ───────────────────────────────────────────

    /** Gesamte Pilgerliste als GeoJSON aktualisieren */
    fun updatePilgrims(pilgrims: Collection<PilgerLocation>) {
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_PILGRIMS) ?: return

        val features = JSONArray()
        pilgrims.forEach { p ->
            features.put(pilgrimToFeature(p))
        }
        val featureCollection = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", features)
        }
        source.setGeoJson(featureCollection.toString())
        Log.v(TAG, "Pilgerkarte aktualisiert: ${pilgrims.size} Pilger")
    }

    /** Einzelnen Pilger hinzufügen oder aktualisieren (Partial Update) */
    fun updateSinglePilgrim(pilgrim: PilgerLocation, allPilgrims: Collection<PilgerLocation>) {
        // GeoJsonSource unterstützt keinen Partial-Update – volle Collection nötig
        updatePilgrims(allPilgrims)
    }

    /** Eigene Position aktualisieren */
    fun updateOwnPosition(lat: Double, lng: Double, bearing: Float) {
        val source = style.getSourceAs<GeoJsonSource>(SOURCE_OWN_POSITION) ?: return
        val feature = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", JSONArray().put(
                JSONObject().apply {
                    put("type", "Feature")
                    put("geometry", JSONObject().apply {
                        put("type", "Point")
                        put("coordinates", JSONArray().put(lng).put(lat))
                    })
                    put("properties", JSONObject().put("bearing", bearing))
                }
            ))
        }
        source.setGeoJson(feature.toString())
    }

    /** Alle Layer ausblenden (wenn Radar deaktiviert) */
    fun setPilgrimsVisible(visible: Boolean) {
        val visibility = if (visible) Property.VISIBLE else Property.NONE
        listOf(
            LAYER_PILGRIM_SHADOW, LAYER_PILGRIM_CIRCLE,
            LAYER_PILGRIM_ICON,   LAYER_PILGRIM_LABEL
        ).forEach { layerId ->
            style.getLayer(layerId)?.setProperties(PropertyFactory.visibility(visibility))
        }
    }

    fun setOwnPositionVisible(visible: Boolean) {
        val visibility = if (visible) Property.VISIBLE else Property.NONE
        listOf(LAYER_OWN_PULSE, LAYER_OWN_DOT).forEach { layerId ->
            style.getLayer(layerId)?.setProperties(PropertyFactory.visibility(visibility))
        }
    }

    /** Kamera auf gegebene Position animieren. */
    fun animateTo(lat: Double, lng: Double, zoom: Double = 14.0) {
        val update = CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom)
        map.animateCamera(update, 800)
    }

    /** POI-Marker als GeoJSON-SymbolLayer rendern. */
    fun updatePois(pois: List<Poi>) {
        val sourceId = "source-pois"
        val layerId  = "layer-pois"
        val fc = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", JSONArray().also { arr ->
                pois.forEach { poi ->
                    arr.put(JSONObject().apply {
                        put("type", "Feature")
                        put("geometry", JSONObject().apply {
                            put("type", "Point")
                            put("coordinates", JSONArray().put(poi.lng).put(poi.lat))
                        })
                        put("properties", JSONObject().apply {
                            put("name",  poi.name)
                            put("emoji", poi.type.emoji)
                            put("type",  poi.type.name)
                        })
                    })
                }
            })
        }
        val existing = style.getSource(sourceId) as? GeoJsonSource
        if (existing != null) {
            existing.setGeoJson(fc.toString())
        } else {
            style.addSource(GeoJsonSource(sourceId, fc.toString()))
            style.addLayer(
                SymbolLayer(layerId, sourceId).withProperties(
                    PropertyFactory.textField(get("emoji")),
                    PropertyFactory.textSize(18f),
                    PropertyFactory.textAllowOverlap(false),
                    PropertyFactory.textIgnorePlacement(false)
                )
            )
        }
    }

    // ─── Tap-Handler ──────────────────────────────────────────────────────

    private fun setupTapListener() {
        map.addOnMapClickListener { latLng ->
            val screenPoint = map.projection.toScreenLocation(latLng)
            val rect = android.graphics.RectF(
                screenPoint.x - 40f, screenPoint.y - 40f,
                screenPoint.x + 40f, screenPoint.y + 40f
            )
            val features = map.queryRenderedFeatures(rect, LAYER_PILGRIM_CIRCLE)
            if (features.isNotEmpty()) {
                val props = features[0].properties() ?: return@addOnMapClickListener false
                val pilgrim = PilgerLocation(
                    socketId    = props.get(PROP_SOCKET_ID)?.asString ?: "",
                    displayName = props.get(PROP_NAME)?.asString ?: "Pilgrim",
                    lat         = features[0].geometry()?.let {
                        val coords = (it as? org.maplibre.geojson.Point)?.coordinates()
                        coords?.get(1) ?: 0.0
                    } ?: 0.0,
                    lng         = features[0].geometry()?.let {
                        val coords = (it as? org.maplibre.geojson.Point)?.coordinates()
                        coords?.get(0) ?: 0.0
                    } ?: 0.0,
                    bearing     = props.get(PROP_BEARING)?.asFloat ?: 0f,
                    speed       = props.get(PROP_SPEED)?.asFloat ?: 0f,
                    isAnonymous = props.get(PROP_IS_ANON)?.asBoolean ?: true
                )
                onPilgrimTapped(pilgrim)
                true
            } else {
                false
            }
        }
    }

    // ─── GeoJSON Helper ───────────────────────────────────────────────────

    private fun pilgrimToFeature(p: PilgerLocation): JSONObject {
        return JSONObject().apply {
            put("type", "Feature")
            put("geometry", JSONObject().apply {
                put("type", "Point")
                put("coordinates", JSONArray().put(p.lng).put(p.lat))
            })
            put("properties", JSONObject().apply {
                put(PROP_SOCKET_ID, p.socketId)
                put(PROP_NAME,      if (p.isAnonymous) "Pilgrim" else p.displayName)
                put(PROP_BEARING,   p.bearing)
                put(PROP_SPEED,     p.speed)
                put(PROP_IS_ANON,   p.isAnonymous)
                put(PROP_ROUTE,     p.route)
                put(PROP_UPDATED_AT, p.updatedAt)
            })
        }
    }

    // ─── Shell-Icon Bitmap erstellen ──────────────────────────────────────

    /**
     * Zeichnet ein Muschel-Icon als Bitmap.
     * Kein externes Asset nötig – wird zur Laufzeit gerendert.
     */
    private fun createShellBitmap(
        namedColor: Int,
        size: Int = 64
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = size * 0.38f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Äußerer Kreis (Hintergrund)
        paint.style = Paint.Style.FILL
        paint.color = namedColor
        canvas.drawCircle(cx, cy, r + 2f, paint)

        // Weißer Ring
        paint.style = Paint.Style.STROKE
        paint.color = Color.WHITE
        paint.strokeWidth = size * 0.06f
        canvas.drawCircle(cx, cy, r, paint)

        // Muschel-Symbol: einfaches Fächermuster aus dem Mittelpunkt
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE

        val fanCount = 7
        val fanRadius = r * 0.78f
        val fanStart = -110f
        val fanSweep = 220f / (fanCount - 1)

        for (i in 0 until fanCount) {
            val angle = Math.toRadians((fanStart + i * fanSweep).toDouble())
            val ex = cx + fanRadius * cos(angle).toFloat()
            val ey = cy + fanRadius * sin(angle).toFloat()

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            linePaint.style = Paint.Style.STROKE
            linePaint.color = Color.WHITE
            linePaint.strokeWidth = if (i == fanCount / 2) size * 0.055f else size * 0.035f
            linePaint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(cx, cy + r * 0.2f, ex, ey, linePaint)
        }

        // Untere Basis-Linie der Muschel
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = size * 0.06f
            strokeCap = Paint.Cap.ROUND
        }
        val baseY = cy + r * 0.22f
        val baseLeft  = cx - r * 0.62f
        val baseRight = cx + r * 0.62f

        // Ovale Basiskurve
        val oval = RectF(baseLeft, baseY - r * 0.15f, baseRight, baseY + r * 0.15f)
        canvas.drawArc(oval, 0f, 180f, false, basePaint)

        return bmp
    }
}
