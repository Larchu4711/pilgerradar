package com.pilgerradar.ui.screens

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.pilgerradar.data.model.ConnectionState
import com.pilgerradar.data.model.PilgerLocation
import com.pilgerradar.data.model.PoiType
import com.pilgerradar.map.PilgerMapManager
import com.pilgerradar.ui.components.PilgerTopBar
import com.pilgerradar.ui.components.PilgrimInfoSheet
import com.pilgerradar.ui.components.RadarFab
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.viewmodel.RadarViewModel
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private val CAMINO_DEFAULT = org.maplibre.android.geometry.LatLng(42.8805, -8.5457)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MapScreen(
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectRoute: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState   by viewModel.uiState.collectAsState()
    val context   = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var mapView       by remember { mutableStateOf<MapView?>(null) }
    var pilgerManager by remember { mutableStateOf<PilgerMapManager?>(null) }
    var tappedPilgrim by remember { mutableStateOf<PilgerLocation?>(null) }

    val locationPermissions = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    LaunchedEffect(Unit) { MapLibre.getInstance(context) }

    LaunchedEffect(uiState.pilgrims) {
        pilgerManager?.updatePilgrims(uiState.pilgrims.values)
    }

    LaunchedEffect(uiState.myLocation) {
        uiState.myLocation?.let { loc ->
            pilgerManager?.updateOwnPosition(loc.lat, loc.lng, loc.bearing)
            pilgerManager?.setOwnPositionVisible(true)
        }
    }

    LaunchedEffect(uiState.isRadarActive) {
        if (!uiState.isRadarActive) pilgerManager?.setOwnPositionVisible(false)
    }

    LaunchedEffect(uiState.pois, uiState.poiFilters) {
        val filtered = uiState.pois.filter { poi ->
            uiState.poiFilters.contains(poi.type)
        }
        pilgerManager?.updatePois(filtered)
    }

    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, event ->
            val mv = mapView ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_START   -> mv.onStart()
                Lifecycle.Event.ON_RESUME  -> mv.onResume()
                Lifecycle.Event.ON_PAUSE   -> mv.onPause()
                Lifecycle.Event.ON_STOP    -> mv.onStop()
                Lifecycle.Event.ON_DESTROY -> mv.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // ── MapLibre Karte ────────────────────────────────────────────────
        AndroidView(
            factory = { ctx ->
                MapView(ctx).also { mv ->
                    mapView = mv
                    mv.onCreate(null)
                    mv.getMapAsync { map ->
                        map.uiSettings.isRotateGesturesEnabled = false
                        map.uiSettings.isCompassEnabled = false
                        map.cameraPosition = CameraPosition.Builder()
                            .target(CAMINO_DEFAULT)
                            .zoom(6.5)
                            .build()
                        map.setStyle(Style.Builder().fromUri(MAP_STYLE_URL)) { style ->
                            pilgerManager = PilgerMapManager(
                                context         = ctx,
                                map             = map,
                                style           = style,
                                onPilgrimTapped = { p -> tappedPilgrim = p }
                            )
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // ── Top Bar ───────────────────────────────────────────────────────
        PilgerTopBar(
            route           = uiState.selectedRoute,
            connection      = uiState.connectionState,
            pilgrimsNearby  = uiState.pilgrims.size,
            onSettingsClick = onOpenSettings,
            modifier        = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        // ── POI Filter Chips ──────────────────────────────────────────────
        AnimatedVisibility(
            visible = uiState.pois.isNotEmpty(),
            enter   = fadeIn() + slideInVertically(),
            exit    = fadeOut() + slideOutVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PoiType.entries.forEach { type ->
                    val selected = uiState.poiFilters.contains(type)
                    FilterChip(
                        selected = selected,
                        onClick  = { viewModel.togglePoiFilter(type) },
                        label    = { Text("${type.emoji} ${type.label}", fontSize = 12.sp) },
                        colors   = FilterChipDefaults.filterChipColors(
                            selectedContainerColor       = PilgerColors.Gold,
                            selectedLabelColor           = PilgerColors.Dark,
                            containerColor               = PilgerColors.Dark.copy(alpha = 0.85f),
                            labelColor                   = PilgerColors.GoldPale
                        )
                    )
                }
            }
        }

        // ── Status-Banner ─────────────────────────────────────────────────
        AnimatedVisibility(
            visible = uiState.statusMessage != null,
            enter   = fadeIn() + slideInVertically(),
            exit    = fadeOut() + slideOutVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 104.dp, start = 16.dp, end = 16.dp)
        ) {
            uiState.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PilgerColors.Brown.copy(alpha = 0.95f)
                ) {
                    Text(
                        text  = msg,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = PilgerColors.GoldPale
                    )
                }
            }
        }

        // ── Side Buttons (Chat + Locate) ───────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Chat FAB with unread badge
            BadgedBox(
                badge = {
                    val unread = uiState.chatUnread
                    if (unread > 0) {
                        Badge(containerColor = PilgerColors.Gold) {
                            Text(
                                text  = unread.coerceAtMost(99).toString(),
                                color = PilgerColors.Dark,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            ) {
                SmallFloatingActionButton(
                    onClick         = { viewModel.markChatRead(); onOpenChat() },
                    containerColor  = PilgerColors.Dark.copy(alpha = 0.92f),
                    contentColor    = PilgerColors.GoldLight,
                    shape           = CircleShape
                ) {
                    Icon(Icons.Default.Chat, contentDescription = "Chat öffnen")
                }
            }

            // Locate FAB (center on own position)
            SmallFloatingActionButton(
                onClick = {
                    uiState.myLocation?.let { loc ->
                        pilgerManager?.animateTo(loc.lat, loc.lng)
                    }
                },
                containerColor = PilgerColors.Dark.copy(alpha = 0.92f),
                contentColor   = PilgerColors.GoldLight,
                shape          = CircleShape
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Mein Standort")
            }
        }

        // ── Bottom: Pilgerzahl-Chip + Radar-FAB ───────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Pilgrim count chip
            AnimatedVisibility(visible = uiState.isRadarActive && uiState.pilgrims.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PilgerColors.Dark.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(PilgerColors.GreenLight)
                        )
                        Text(
                            text  = "${uiState.pilgrims.size} Pilger in der Nähe",
                            style = MaterialTheme.typography.labelMedium,
                            color = PilgerColors.GoldPale,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Connection state chip
            AnimatedVisibility(visible = uiState.connectionState == ConnectionState.DEMO) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PilgerColors.Gold.copy(alpha = 0.92f)
                ) {
                    Text(
                        text     = "🎭 Demo-Modus",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        style    = MaterialTheme.typography.labelSmall,
                        color    = PilgerColors.Dark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!locationPermissions.allPermissionsGranted && uiState.isRadarActive) {
                PermissionCard { locationPermissions.launchMultiplePermissionRequest() }
            }

            RadarFab(
                isActive = uiState.isRadarActive,
                onClick  = {
                    if (!locationPermissions.allPermissionsGranted)
                        locationPermissions.launchMultiplePermissionRequest()
                    else
                        viewModel.toggleRadar()
                }
            )
        }

        // ── Pilgrim Info-Sheet ─────────────────────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp)
        ) {
            PilgrimInfoSheet(
                pilgrim     = tappedPilgrim,
                myLat       = uiState.myLocation?.lat,
                myLng       = uiState.myLocation?.lng,
                routeTrack  = uiState.routeTrack,
                onDismiss   = { tappedPilgrim = null },
                onBuenCamino = { viewModel.sendMessage("🐚 Buen Camino!") }
            )
        }
    }
}

@Composable
fun PermissionCard(onRequest: () -> Unit) {
    Surface(
        modifier = Modifier.padding(horizontal = 32.dp),
        shape    = RoundedCornerShape(12.dp),
        color    = PilgerColors.Dark.copy(alpha = 0.95f),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("📍", fontSize = 28.sp)
            Text(
                text  = "Standort-Berechtigung benötigt",
                fontWeight = FontWeight.Bold,
                color = PilgerColors.GoldPale
            )
            Text(
                text  = "Damit du auf dem Radar sichtbar bist, braucht PilgerRadar Zugriff auf deinen Standort.",
                style = MaterialTheme.typography.bodySmall,
                color = PilgerColors.Stone
            )
            Button(
                onClick = onRequest,
                colors  = ButtonDefaults.buttonColors(containerColor = PilgerColors.Gold)
            ) {
                Text("Berechtigung erteilen", fontWeight = FontWeight.Bold, color = PilgerColors.Dark)
            }
        }
    }
}
