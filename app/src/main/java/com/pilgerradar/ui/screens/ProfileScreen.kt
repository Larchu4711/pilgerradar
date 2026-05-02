package com.pilgerradar.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pilgerradar.data.model.Badge
import com.pilgerradar.data.model.PilgrimStats
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.viewmodel.RadarViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings
    val stats    = uiState.stats
    val badges   = uiState.badges

    Scaffold(
        containerColor = PilgerColors.Dark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text       = "Mein Profil",
                        fontWeight = FontWeight.Bold,
                        color      = PilgerColors.GoldPale
                    )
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
        LazyColumn(
            modifier       = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ── Avatar + Name ─────────────────────────────────────────────
            item {
                Column(
                    modifier            = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(PilgerColors.Gold),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text     = settings.avatarEmoji,
                            fontSize = 40.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text       = if (settings.isAnonymous) "Anonymer Pilger" else settings.displayName,
                        style      = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color      = PilgerColors.GoldPale
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text  = "${uiState.selectedRoute.emoji} ${uiState.selectedRoute.nameDE}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PilgerColors.GoldLight
                    )
                }
            }

            // ── Stats Cards ───────────────────────────────────────────────
            item {
                if (stats != null) {
                    StatsGrid(stats = stats)
                } else {
                    Card(
                        shape  = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text     = "Starte den Radar, um Statistiken zu sammeln.",
                            modifier = Modifier.padding(16.dp),
                            color    = PilgerColors.Stone,
                            style    = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // ── Badges ────────────────────────────────────────────────────
            item {
                Text(
                    text       = "Abzeichen (${badges.size}/8)",
                    style      = MaterialTheme.typography.titleSmall,
                    color      = PilgerColors.GoldLight,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (badges.isEmpty()) {
                item {
                    Card(
                        shape  = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.2f))
                    ) {
                        Column(
                            modifier            = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("🎖️", fontSize = 32.sp)
                            Text(
                                text      = "Noch keine Abzeichen verdient.\nLauf mehr Kilometer!",
                                color     = PilgerColors.Stone,
                                style     = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(badges, key = { it.id }) { badge ->
                    BadgeCard(badge = badge)
                }
            }
        }
    }
}

@Composable
private fun StatsGrid(stats: PilgrimStats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                emoji = "🚶",
                label = "Km gelaufen",
                value = "${"%.1f".format(stats.kilometers)} km",
                modifier = Modifier.weight(1f)
            )
            StatCard(
                emoji = "👥",
                label = "Pilger getroffen",
                value = "${stats.pilgrimsMet}",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                emoji = "💬",
                label = "Nachrichten",
                value = "${stats.chatMessagesSent}",
                modifier = Modifier.weight(1f)
            )
            StatCard(
                emoji = "📅",
                label = "Aktive Tage",
                value = "${stats.activeDays}",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                emoji = "🎭",
                label = "Sessions",
                value = "${stats.sessions}",
                modifier = Modifier.weight(1f)
            )
            StatCard(
                emoji = "🗺️",
                label = "Routen",
                value = "${stats.routesVisited.size}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatCard(
    emoji: String,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape    = RoundedCornerShape(12.dp),
        colors   = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(emoji, fontSize = 22.sp)
            Text(
                text       = value,
                style      = MaterialTheme.typography.titleMedium,
                color      = PilgerColors.GoldPale,
                fontWeight = FontWeight.Bold
            )
            Text(
                text  = label,
                style = MaterialTheme.typography.labelSmall,
                color = PilgerColors.Stone
            )
        }
    }
}

@Composable
private fun BadgeCard(badge: Badge) {
    Card(
        shape  = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PilgerColors.Gold.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(PilgerColors.Gold.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(badge.emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text       = badge.title,
                    style      = MaterialTheme.typography.bodyMedium,
                    color      = PilgerColors.GoldPale,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text  = badge.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = PilgerColors.Stone
                )
            }
        }
    }
}
