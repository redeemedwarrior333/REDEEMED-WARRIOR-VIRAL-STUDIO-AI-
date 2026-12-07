package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CoachMessage
import com.example.data.model.CreatorHistoryItem
import com.example.data.model.HistoryType
import com.example.data.model.SubscriptionTier
import com.example.data.model.UserProfile
import com.example.ui.components.CopyAndShareRow
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GoldBadge
import com.example.ui.components.LoadingGlowCard
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TierLockNotice
import com.example.ui.components.shareTextContent
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.HotPink
import com.example.ui.theme.VelvetCardElevated
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.ActionUiState
import com.example.ui.viewmodel.StudioMainViewModel

@Composable
fun ViralCoachScreen(
    mainVm: StudioMainViewModel,
    profile: UserProfile,
    brandVoice: BrandVoiceProfile?,
    messages: List<CoachMessage>,
    onUpgradeClick: () -> Unit
) {
    val streamState by mainVm.coachStreamState.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "Review my video idea",
        "Improve a weak hook",
        "Help me clarify my niche",
        "Explain my viral scores",
        "Suggest growth experiments",
        "Monetize my audience"
    )

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_coach_avatar),
                        contentDescription = "AI Viral Coach",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text("AI Viral Coach", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
                        Text(
                            text = if (brandVoice?.brandName?.isNotBlank() == true) {
                                "Synced to ${brandVoice.brandName}"
                            } else {
                                "Personalized growth strategist (Pro+ • 1 cr/msg)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneGold
                        )
                    }
                }
                if (messages.isNotEmpty()) {
                    TextButton(onClick = { mainVm.clearCoachHistory() }) {
                        Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (profile.tier == SubscriptionTier.FREE && !profile.isAdminRole) {
                TierLockNotice("Warrior Creator Pro", onUpgradeClick)
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            input = prompt
                        },
                        label = { Text(prompt) }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && streamState is ActionUiState.Idle) {
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GoldBadge("WARRIOR STRATEGIST READY")
                                Text(
                                    "Ask me to review a video concept, rewrite a hook, diagnose retention drops, or map a monetization funnel for your audience.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmIvory
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.sender == "USER"
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 580.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isUser) DeepMagenta else VelvetCardElevated)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = msg.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmIvory
                            )
                        }
                    }
                }

                when (val ui = streamState) {
                    is ActionUiState.Loading -> item { LoadingGlowCard("Coach is analyzing your brand voice & metrics...") }
                    is ActionUiState.Streaming -> item {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 580.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(VelvetCardElevated)
                                .padding(14.dp)
                        ) {
                            Text(ui.text, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                        }
                    }
                    is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                    else -> Unit
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask your Viral Coach...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coach_input")
                )
                Button(
                    onClick = {
                        val toSend = input
                        input = ""
                        mainVm.sendCoachMessage(toSend)
                    },
                    enabled = input.isNotBlank() && streamState !is ActionUiState.Loading && streamState !is ActionUiState.Streaming,
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("coach_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Coach")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    itemsList: List<CreatorHistoryItem>,
    mainVm: StudioMainViewModel,
    onShowBanner: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("ALL") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CreatorHistoryItem?>(null) }
    var expandedItemId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(itemsList, searchQuery, selectedType, favoritesOnly) {
        itemsList.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.summary.contains(searchQuery, ignoreCase = true) ||
                item.contentBody.contains(searchQuery, ignoreCase = true)
            val matchesType = selectedType == "ALL" || item.type == selectedType
            val matchesFav = !favoritesOnly || item.favorite
            matchesQuery && matchesType && matchesFav
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Creator History",
                    subtitle = "Search, edit, favorite, delete, and export your saved analyses, hooks, scripts & plans",
                    trailing = {
                        if (filtered.isNotEmpty()) {
                            OutlinedButton(onClick = {
                                val bundle = filtered.take(10).joinToString("\n\n---\n\n") {
                                    "${it.title} (${HistoryType.fromRaw(it.type).label})\n${it.contentBody}"
                                }
                                shareTextContent(context, "Redeemed Warrior Studio Export", bundle)
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampagneGold)
                                Spacer(Modifier.width(4.dp))
                                Text("Export All", color = ChampagneGold)
                            }
                        }
                    }
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Search analyses, scripts, hooks, notes...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favorites") }
                    )
                    FilterChip(
                        selected = selectedType == "ALL",
                        onClick = { selectedType = "ALL" },
                        label = { Text("All") }
                    )
                    HistoryType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t.name,
                            onClick = { selectedType = t.name },
                            label = { Text(t.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No saved items match your filter", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                            Text("Generate hooks, scripts, or video analyses and they will automatically appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val expanded = expandedItemId == item.id
                    LuxuryCard(
                        highlighted = item.favorite,
                        onClick = { expandedItemId = if (expanded) null else item.id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GoldBadge("${HistoryType.fromRaw(item.type).label} • ${item.platform}")
                                Row {
                                    IconButton(onClick = { mainVm.toggleFavoriteHistory(item) }) {
                                        Icon(
                                            imageVector = if (item.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (item.favorite) HotPink else ChampagneGold
                                        )
                                    }
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ChampagneGold)
                                    }
                                    IconButton(onClick = { mainVm.deleteHistoryItem(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorCrimson)
                                    }
                                }
                            }
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                            if (item.summary.isNotBlank()) {
                                Text(item.summary, style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                            }
                            if (item.notes.isNotBlank()) {
                                Text("Notes: ${item.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (expanded) {
                                Spacer(Modifier.height(4.dp))
                                Text(item.contentBody, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Spacer(Modifier.height(8.dp))
                                CopyAndShareRow(
                                    copyText = "${item.title}\n\n${item.contentBody}",
                                    shareTitle = item.title,
                                    onCopied = { onShowBanner("Copied to clipboard.") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        var editTitle by remember(item.id) { mutableStateOf(item.title) }
        var editNotes by remember(item.id) { mutableStateOf(item.notes) }
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Edit Saved Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Creator Notes") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mainVm.updateHistoryItem(item, editTitle.trim().ifBlank { item.title }, editNotes.trim())
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
