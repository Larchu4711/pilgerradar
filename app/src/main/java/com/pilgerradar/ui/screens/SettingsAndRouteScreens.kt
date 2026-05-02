package com.pilgerradar.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pilgerradar.data.model.CaminoRoutes
import com.pilgerradar.data.model.PoiType
import com.pilgerradar.data.model.Visibility
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.viewmodel.RadarViewModel

private val AVATAR_EMOJIS = listOf("🐚", "⛪", "🥾", "🎒", "🧭", "✝️", "🌟", "🦅")

// ─── SETTINGS SCREEN ─────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState  by viewModel.uiState.collectAsState()
    val settings = uiState.settings
    var nameInput by remember { mutableStateOf(settings.displayName) }

    Scaffold(
        containerColor = PilgerColors.Dark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text  = "Einstellungen",
                        fontWeight = FontWeight.Bold,
                        color = PilgerColors.GoldPale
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

            // ─── Profil ───────────────────────────────────────────────────
            item {
                SettingsSection("👤 Profil") {
                    OutlinedTextField(
                        value         = nameInput,
                        onValueChange = {
                            nameInput = it
                            viewModel.updateDisplayName(it)
                        },
                        label   = { Text("Anzeigename", color = PilgerColors.Stone) },
                        modifier = Modifier.fillMaxWidth(),
                        shape   = RoundedCornerShape(12.dp),
                        colors  = OutlinedTextFieldDefaults.colors(
                            focusedTextColor     = PilgerColors.GoldPale,
                            unfocusedTextColor   = PilgerColors.GoldPale,
                            focusedBorderColor   = PilgerColors.Gold,
                            unfocusedBorderColor = PilgerColors.Brown,
                            cursorColor          = PilgerColors.Gold
                        )
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text  = "Avatar",
                        style = MaterialTheme.typography.labelMedium,
                        color = PilgerColors.Stone
                    )
                    Spacer(Modifier.height(8.dp))

                    // Avatar Emoji Picker
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AVATAR_EMOJIS.forEach { emoji ->
                            val selected = settings.avatarEmoji == emoji
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) PilgerColors.Gold else PilgerColors.Brown
                                    )
                                    .clickable { viewModel.updateAvatarEmoji(emoji) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }

            // ─── Sichtbarkeit ─────────────────────────────────────────────
            item {
                SettingsSection("👁️ Sichtbarkeit") {
                    Visibility.entries.forEach { vis ->
                        val isSelected = settings.visibility == vis
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.setVisibility(vis) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) PilgerColors.Gold else PilgerColors.Brown
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector        = Icons.Default.Check,
                                        contentDescription = null,
                                        tint               = PilgerColors.Dark,
                                        modifier           = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text  = vis.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) PilgerColors.GoldPale else PilgerColors.Stone,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            // ─── Datenschutz ──────────────────────────────────────────────
            item {
                SettingsSection("🔒 Datenschutz") {
                    SettingsToggle(
                        title    = "Anonym",
                        subtitle = "Dein Name wird anderen Pilgern nicht angezeigt",
                        checked  = settings.isAnonymous,
                        onToggle = { viewModel.toggleAnonymous() }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color    = PilgerColors.Brown
                    )
                    SettingsToggle(
                        title    = "Standort-Unschärfe (±500 m)",
                        subtitle = "Dein genauer Standort wird auf ~500m gerundet",
                        checked  = settings.locationBlur,
                        onToggle = { viewModel.toggleLocationBlur() }
                    )
                }
            }

            // ─── Auto-Aus Timer ───────────────────────────────────────────
            item {
                SettingsSection("⏱️ Auto-Aus") {
                    val minutes = settings.autoOffMinutes
                    Text(
                        text  = if (minutes == 0) "Nie automatisch deaktivieren"
                        else "Radar nach $minutes Minuten deaktivieren",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PilgerColors.GoldPale
                    )
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value         = minutes.toFloat(),
                        onValueChange = { viewModel.setAutoOff(it.toInt()) },
                        valueRange    = 0f..120f,
                        steps         = 11,
                        colors        = SliderDefaults.colors(
                            thumbColor            = PilgerColors.Gold,
                            activeTrackColor      = PilgerColors.Gold,
                            inactiveTrackColor    = PilgerColors.Brown
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Nie", style = MaterialTheme.typography.labelSmall, color = PilgerColors.Stone)
                        Text("2 h",  style = MaterialTheme.typography.labelSmall, color = PilgerColors.Stone)
                    }
                }
            }

            // ─── POI Filter ───────────────────────────────────────────────
            item {
                SettingsSection("🏛️ Karten-POIs") {
                    Text(
                        text  = "Angezeigte Orte auf der Karte",
                        style = MaterialTheme.typography.bodySmall,
                        color = PilgerColors.Stone
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PoiType.entries.forEach { type ->
                            val enabled = settings.poiFilters.contains(type)
                            SettingsToggle(
                                title    = "${type.emoji} ${type.label}",
                                subtitle = "",
                                checked  = enabled,
                                onToggle = { viewModel.togglePoiFilter(type) }
                            )
                        }
                    }
                }
            }

            // ─── Info ─────────────────────────────────────────────────────
            item {
                SettingsSection("ℹ️ Info") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        InfoRow("Version", "1.0.0")
                        InfoRow("Datenschutz", "Keine dauerhafte Standortdaten-Speicherung")
                        InfoRow("Backend", "Socket.io · Node.js · OpenStreetMap")
                        InfoRow("Entwickelt in", "Fisterra, Galicien 🌅")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PilgerColors.Brown.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text     = title,
                style    = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color    = PilgerColors.GoldLight,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            content()
        }
    }
}

@Composable
fun SettingsToggle(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                color = PilgerColors.GoldPale)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PilgerColors.Stone)
            }
        }
        Switch(
            checked         = checked,
            onCheckedChange = { onToggle() },
            colors          = SwitchDefaults.colors(
                checkedThumbColor  = PilgerColors.Dark,
                checkedTrackColor  = PilgerColors.Gold,
                uncheckedThumbColor = PilgerColors.Stone,
                uncheckedTrackColor = PilgerColors.Brown
            )
        )
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text     = label,
            style    = MaterialTheme.typography.bodySmall,
            color    = PilgerColors.Stone,
            modifier = Modifier.weight(1f)
        )
        Text(
            text       = value,
            style      = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color      = PilgerColors.GoldPale
        )
    }
}

// ─── ROUTE SELECT SCREEN ──────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteSelectScreen(
    onBack: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = PilgerColors.Dark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text  = "Route wählen",
                        fontWeight = FontWeight.Bold,
                        color = PilgerColors.GoldPale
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text     = "Wähle deinen Jakobsweg",
                    style    = MaterialTheme.typography.titleMedium,
                    color    = PilgerColors.GoldLight,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            items(CaminoRoutes.all) { route ->
                val isSelected = route.id == uiState.selectedRoute.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.selectRoute(route.id)
                            onBack()
                        },
                    shape  = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected)
                            PilgerColors.Gold.copy(alpha = 0.12f)
                        else PilgerColors.Brown.copy(alpha = 0.25f)
                    ),
                    border = if (isSelected) BorderStroke(2.dp, PilgerColors.Gold) else null
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(route.emoji, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text       = route.nameDE,
                                fontWeight = FontWeight.Bold,
                                color      = PilgerColors.GoldPale
                            )
                            Text(
                                text  = "~${route.lengthKm} km",
                                style = MaterialTheme.typography.bodySmall,
                                color = PilgerColors.Stone
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector        = Icons.Default.Check,
                                contentDescription = null,
                                tint               = PilgerColors.Gold
                            )
                        }
                    }
                }
            }
        }
    }
}
