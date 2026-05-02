package com.pilgerradar.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.pilgerradar.data.model.ChatMessage
import com.pilgerradar.ui.theme.PilgerColors
import com.pilgerradar.viewmodel.RadarViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onBack: () -> Unit,
    viewModel: RadarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    var nearbyOnly by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val myLat = uiState.myLocation?.lat
    val myLng = uiState.myLocation?.lng
    val messages = remember(uiState.chatMessages, nearbyOnly, myLat, myLng) {
        if (nearbyOnly && myLat != null && myLng != null) {
            uiState.chatMessages.filter { msg ->
                if (msg.lat != null && msg.lng != null) {
                    com.pilgerradar.util.GeoUtils.haversineKm(myLat, myLng, msg.lat, msg.lng) <= 10.0
                } else true
            }
        } else {
            uiState.chatMessages
        }
    }

    // Scroll to bottom on new message (reverse = true means index 0 is newest)
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    Scaffold(
        containerColor = PilgerColors.Dark,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text  = "Pilgerchat",
                            fontWeight = FontWeight.Bold,
                            color = PilgerColors.GoldPale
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
                            imageVector         = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription  = "Zurück",
                            tint                = PilgerColors.GoldLight
                        )
                    }
                },
                actions = {
                    // 10km filter chip
                    FilterChip(
                        selected = nearbyOnly,
                        onClick  = { nearbyOnly = !nearbyOnly },
                        label    = { Text("< 10 km", fontSize = 12.sp) },
                        modifier = Modifier.padding(end = 8.dp),
                        colors   = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PilgerColors.Gold,
                            selectedLabelColor     = PilgerColors.Dark,
                            containerColor         = PilgerColors.Brown,
                            labelColor             = PilgerColors.GoldPale
                        )
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PilgerColors.Dark.copy(alpha = 0.95f)
                )
            )
        },
        bottomBar = {
            ChatInputBar(
                value         = inputText,
                onValueChange = { inputText = it },
                onSend        = {
                    if (inputText.isNotBlank()) {
                        viewModel.sendMessage(inputText.trim())
                        inputText = ""
                    }
                },
                enabled = uiState.connectionState != com.pilgerradar.data.model.ConnectionState.DISCONNECTED
            )
        }
    ) { padding ->
        if (messages.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🐚", style = MaterialTheme.typography.displayMedium)
                    Text(
                        text  = "Noch keine Nachrichten.",
                        color = PilgerColors.Stone,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text  = "Sag Hallo! Buen Camino! 👋",
                        color = PilgerColors.Stone,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            // Reversed list: newest at bottom, index 0 = newest
            LazyColumn(
                state          = listState,
                modifier       = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                reverseLayout  = true
            ) {
                itemsIndexed(
                    items = messages.asReversed(),
                    key   = { _, msg -> msg.id }
                ) { _, msg ->
                    ChatBubble(message = msg, isMine = msg.isOwn)
                }
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage, isMine: Boolean) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val time = remember(message.timestamp) { timeFormat.format(Date(message.timestamp)) }

    val bubbleColor  = if (isMine) PilgerColors.Gold else PilgerColors.Brown
    val textColor    = if (isMine) PilgerColors.Dark  else PilgerColors.GoldPale
    val alignment    = if (isMine) Alignment.End       else Alignment.Start
    val cornerRadius = if (isMine)
        RoundedCornerShape(topStart = 14.dp, topEnd = 2.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    else
        RoundedCornerShape(topStart = 2.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        // Sender + timestamp header (only for others)
        if (!isMine) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
            ) {
                Text(
                    text  = "🐚",
                    fontSize = 14.sp
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text  = message.sender,
                    style = MaterialTheme.typography.labelSmall,
                    color = PilgerColors.GoldLight,
                    fontWeight = FontWeight.SemiBold
                )
                message.flag?.let { flag ->
                    Spacer(Modifier.width(4.dp))
                    Text(text = flag, fontSize = 12.sp)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text  = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = PilgerColors.Stone
                )
            }
        }

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(cornerRadius)
                .background(bubbleColor)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text  = message.text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Timestamp for own messages
        if (isMine) {
            Text(
                text     = time,
                modifier = Modifier.padding(top = 2.dp, end = 4.dp),
                style    = MaterialTheme.typography.labelSmall,
                color    = PilgerColors.Stone
            )
        }
    }
}

@Composable
fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean
) {
    Surface(
        color          = PilgerColors.Dark.copy(alpha = 0.97f),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value         = value,
                onValueChange = onValueChange,
                modifier      = Modifier.weight(1f),
                placeholder   = {
                    Text(
                        text  = if (enabled) "Buen Camino! 🐚" else "Nicht verbunden…",
                        color = PilgerColors.Stone
                    )
                },
                enabled  = enabled,
                maxLines = 3,
                shape    = RoundedCornerShape(24.dp),
                colors   = OutlinedTextFieldDefaults.colors(
                    focusedTextColor      = PilgerColors.GoldPale,
                    unfocusedTextColor    = PilgerColors.GoldPale,
                    focusedBorderColor    = PilgerColors.Gold,
                    unfocusedBorderColor  = PilgerColors.Brown,
                    cursorColor           = PilgerColors.Gold,
                    focusedContainerColor = PilgerColors.Brown.copy(alpha = 0.3f)
                )
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onSend,
                enabled = enabled && value.isNotBlank()
            ) {
                Icon(
                    imageVector        = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Senden",
                    tint               = if (enabled && value.isNotBlank()) PilgerColors.Gold
                    else PilgerColors.Stone
                )
            }
        }
    }
}
