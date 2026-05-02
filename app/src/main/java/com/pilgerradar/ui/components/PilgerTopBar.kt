package com.pilgerradar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pilgerradar.data.model.CaminoRoute
import com.pilgerradar.data.model.ConnectionState
import com.pilgerradar.ui.theme.PilgerColors

@Composable
fun PilgerTopBar(
    route: CaminoRoute,
    connection: ConnectionState,
    pilgrimsNearby: Int,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (connection) {
        ConnectionState.CONNECTED    -> "Live" to PilgerColors.GreenLight
        ConnectionState.CONNECTING   -> "Verbinde..." to PilgerColors.GoldLight
        ConnectionState.DEMO         -> "Demo-Modus" to PilgerColors.Gold
        ConnectionState.DISCONNECTED -> "Offline" to PilgerColors.Stone
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PilgerColors.Dark.copy(alpha = 0.92f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "🐚", color = PilgerColors.GoldLight, fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${route.emoji} ${route.nameDE}",
                color = PilgerColors.GoldPale,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "$pilgrimsNearby Pilger in der Naehe",
                color = PilgerColors.Stone,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, color = PilgerColors.GoldPale, style = MaterialTheme.typography.labelMedium)
        }
        IconButton(onClick = onSettingsClick) {
            Icon(Icons.Filled.Settings, contentDescription = "Einstellungen", tint = PilgerColors.GoldLight)
        }
    }
}
