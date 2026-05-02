package com.pilgerradar.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pilgerradar.data.model.CaminoRoutes
import com.pilgerradar.data.model.PilgerLocation
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.util.GeoUtils
import org.maplibre.android.geometry.LatLng

@Composable
fun PilgrimInfoSheet(
    pilgrim: PilgerLocation?,
    myLat: Double?,
    myLng: Double?,
    routeTrack: List<LatLng> = emptyList(),
    onDismiss: () -> Unit,
    onBuenCamino: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = pilgrim != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + fadeOut()
    ) {
        pilgrim ?: return@AnimatedVisibility

        val route = CaminoRoutes.byId(pilgrim.route)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = PilgerColors.Dark.copy(alpha = 0.97f),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    // ─── Header ───────────────────────────────────────────
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pilgrim.isAnonymous) PilgerColors.Brown
                                    else PilgerColors.Gold
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (pilgrim.isAnonymous) "❓" else pilgrim.emoji,
                                fontSize = 26.sp
                            )
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pilgrim.isAnonymous) "Anonymer Pilger" else pilgrim.displayName,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = PilgerColors.GoldPale
                            )
                            Text(
                                text = "${route.emoji} ${route.nameDE}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PilgerColors.GoldLight
                            )
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Schließen",
                                tint = PilgerColors.Stone
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // ─── Route Progress Bar ────────────────────────────────
                    if (routeTrack.isNotEmpty()) {
                        val progressFraction = GeoUtils.progressOf(
                            track = routeTrack,
                            p = LatLng(pilgrim.lat, pilgrim.lng)
                        ).coerceIn(0f, 1f)
                        val progressPct = (progressFraction * 100).toInt()

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Route-Fortschritt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PilgerColors.Stone
                                )
                                Text(
                                    text = "$progressPct %",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PilgerColors.GoldLight,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = PilgerColors.Gold,
                                trackColor = PilgerColors.Brown,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                    }

                    HorizontalDivider(color = PilgerColors.Brown)
                    Spacer(Modifier.height(14.dp))

                    // ─── Stats Row ────────────────────────────────────────
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatItem(
                            icon = "🚶",
                            value = if (pilgrim.speed > 0.5f) "${pilgrim.speed.toInt()} km/h"
                            else "Ruhend",
                            label = "Tempo"
                        )

                        if (myLat != null && myLng != null) {
                            val dist = GeoUtils.haversineKm(myLat, myLng, pilgrim.lat, pilgrim.lng)
                            StatItem(
                                icon = "📏",
                                value = if (dist < 1.0) "${(dist * 1000).toInt()} m"
                                else "${"%.1f".format(dist)} km",
                                label = "Entfernung"
                            )
                        }

                        val ago = (System.currentTimeMillis() - pilgrim.updatedAt) / 1000
                        StatItem(
                            icon = "🕐",
                            value = when {
                                ago < 60   -> "gerade eben"
                                ago < 3600 -> "${ago / 60} Min."
                                else       -> "${ago / 3600} Std."
                            },
                            label = "Zuletzt aktiv"
                        )
                    }

                    // ─── Bearing ──────────────────────────────────────────
                    if (pilgrim.bearing > 0f) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Navigation,
                                contentDescription = null,
                                tint = PilgerColors.GreenLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Läuft Richtung ${GeoUtils.cardinal(pilgrim.bearing.toDouble())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PilgerColors.Stone
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // ─── Buen Camino Button ───────────────────────────────
                    Button(
                        onClick = {
                            onBuenCamino?.invoke()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PilgerColors.Gold,
                            contentColor = PilgerColors.Dark
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "🐚 Buen Camino!",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(icon: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            color = PilgerColors.GoldPale
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PilgerColors.Stone
        )
    }
}
