package com.pilgerradar.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pilgerradar.ui.theme.PilgerColors

@Composable
fun RadarFab(
    isActive: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "radar-pulse")
    val pulse by transition.animateFloatAsState(
        initialValue = 1f,
        targetValue = if (isActive) 1.18f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Box(contentAlignment = Alignment.Center) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .scale(pulse)
                    .background(PilgerColors.GoldLight.copy(alpha = 0.25f), CircleShape)
            )
        }
        FloatingActionButton(
            onClick = onClick,
            containerColor = if (isActive) PilgerColors.Gold else PilgerColors.Brown,
            contentColor = if (isActive) Color.White else PilgerColors.GoldPale,
            shape = CircleShape
        ) {
            Icon(
                imageVector = if (isActive) Icons.Filled.LocationOn else Icons.Filled.LocationOff,
                contentDescription = if (isActive) "Radar deaktivieren" else "Radar aktivieren"
            )
        }
    }
}
