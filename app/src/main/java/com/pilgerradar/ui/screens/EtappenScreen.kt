package com.pilgerradar.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pilgerradar.data.model.Etappe
import com.pilgerradar.data.model.WeatherForecast
import com.pilgerradar.data.model.WeatherSlot
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.viewmodel.RadarViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EtappenScreen(
    onBack: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = PilgerColors.Dark,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text       = "Etappen",
                            fontWeight = FontWeight.Bold,
                            color      = PilgerColors.GoldPale
                        )
                        Text(
                            text  = "${uiState.selectedRoute.emoji} ${uiState.selectedRoute.nameDE}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PilgerColors.GoldLight
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector        = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Zurück",
                            tint               = PilgerColors.GoldLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PilgerColors.Dark.copy(alpha = 0.95f)
                )
            )
        }
    ) { padding ->
        if (uiState.etappen.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🗺️", style = MaterialTheme.typography.displayMedium)
                    Text(
                        text  = "Etappen werden geladen…",
                        color = PilgerColors.Stone,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier       = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ── Höhenprofil ──────────────────────────────────────────
                item {
                    ElevationProfileCard(etappen = uiState.etappen)
                }

                // ── Wetter (3 Tage) ───────────────────────────────────────
                uiState.weather?.let { forecast ->
                    item {
                        WeatherCard(forecast = forecast)
                    }
                }

                // ── Etappen-Liste ─────────────────────────────────────────
                item {
                    Text(
                        text     = "${uiState.etappen.size} Etappen",
                        style    = MaterialTheme.typography.titleSmall,
                        color    = PilgerColors.GoldLight,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(uiState.etappen, key = { it.index }) { etappe ->
                    EtappeCard(etappe = etappe)
                }
            }
        }
    }
}

@Composable
private fun ElevationProfileCard(etappen: List<Etappe>) {
    // Collect all elevation points
    val points = etappen.flatMap { it.elevationProfile }
    if (points.isEmpty()) return

    val minElev = (points.minOrNull() ?: 0f).toDouble()
    val maxElev = (points.maxOrNull() ?: 1000f).toDouble()
    val elevRange = (maxElev - minElev).coerceAtLeast(1.0)

    Card(
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text     = "Höhenprofil",
                style    = MaterialTheme.typography.titleSmall,
                color    = PilgerColors.GoldLight,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val w = size.width
                val h = size.height
                val n = points.size
                if (n < 2) return@Canvas

                val stepX = w / (n - 1).toFloat()

                // Build path
                val path = Path()
                val fillPath = Path()

                points.forEachIndexed { i, elev ->
                    val x = i * stepX
                    val y = h - ((elev.toDouble() - minElev) / elevRange * h * 0.85).toFloat()
                    if (i == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo((n - 1) * stepX, h)
                fillPath.close()

                // Fill gradient
                drawPath(
                    path  = fillPath,
                    brush = Brush.verticalGradient(
                        colors     = listOf(
                            PilgerColors.Gold.copy(alpha = 0.45f),
                            PilgerColors.Gold.copy(alpha = 0.05f)
                        ),
                        startY = 0f,
                        endY   = h
                    )
                )

                // Stroke line
                drawPath(
                    path  = path,
                    color = PilgerColors.Gold,
                    style = Stroke(
                        width = 2.5f,
                        cap   = StrokeCap.Round,
                        join  = StrokeJoin.Round
                    )
                )

                // Grid lines (3)
                for (i in 1..3) {
                    val y = h * i / 4f
                    drawLine(
                        color       = PilgerColors.Stone.copy(alpha = 0.3f),
                        start       = Offset(0f, y),
                        end         = Offset(w, y),
                        strokeWidth = 1f
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text  = "Min: ${minElev.toInt()} m",
                    style = MaterialTheme.typography.labelSmall,
                    color = PilgerColors.Stone
                )
                Text(
                    text  = "Max: ${maxElev.toInt()} m",
                    style = MaterialTheme.typography.labelSmall,
                    color = PilgerColors.Stone
                )
            }
        }
    }
}

@Composable
private fun WeatherCard(forecast: WeatherForecast) {
    Card(
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text     = "Wetter · ${forecast.location}",
                style    = MaterialTheme.typography.titleSmall,
                color    = PilgerColors.GoldLight,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Current weather
                WeatherSlotItem(
                    emoji = forecast.current.emoji,
                    label = "Jetzt",
                    tempC = forecast.current.tempC.toDouble(),
                    descr = forecast.current.description
                )

                // Next 3 daily forecast slots
                forecast.daily.take(3).forEachIndexed { idx, slot ->
                    val dayLabel = when (idx) {
                        0    -> "Morgen"
                        1    -> "+2 Tage"
                        else -> "+3 Tage"
                    }
                    WeatherSlotItem(
                        emoji = slot.emoji,
                        label = dayLabel,
                        tempC = slot.tempC.toDouble(),
                        descr = slot.description
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherSlotItem(
    emoji: String,
    label: String,
    tempC: Double,
    descr: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(emoji, fontSize = 26.sp)
        Text(
            text  = "${"%.0f".format(tempC)}°",
            style = MaterialTheme.typography.bodyMedium,
            color = PilgerColors.GoldPale,
            fontWeight = FontWeight.Bold
        )
        Text(
            text  = label,
            style = MaterialTheme.typography.labelSmall,
            color = PilgerColors.Stone
        )
    }
}

@Composable
private fun EtappeCard(etappe: Etappe) {
    Card(
        shape  = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stage number badge
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(PilgerColors.Gold),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text       = "${etappe.index}",
                    color      = PilgerColors.Dark,
                    fontWeight = FontWeight.Bold,
                    style      = MaterialTheme.typography.titleSmall
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text       = "${etappe.from} → ${etappe.to}",
                    style      = MaterialTheme.typography.bodyMedium,
                    color      = PilgerColors.GoldPale,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text  = "📏 ${"%.1f".format(etappe.distanceKm)} km",
                        style = MaterialTheme.typography.bodySmall,
                        color = PilgerColors.Stone
                    )
                    Text(
                        text  = "⬆️ ${etappe.ascentM.toInt()} m",
                        style = MaterialTheme.typography.bodySmall,
                        color = PilgerColors.Stone
                    )
                    if (etappe.descentM > 0) {
                        Text(
                            text  = "⬇️ ${etappe.descentM.toInt()} m",
                            style = MaterialTheme.typography.bodySmall,
                            color = PilgerColors.Stone
                        )
                    }
                }
            }
        }
    }
}
