package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.ContentCalendarEntry
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GoldBadge
import com.example.ui.components.LoadingGlowCard
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TierLockNotice
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.ActionUiState
import com.example.ui.viewmodel.CreatorToolsViewModel
import com.example.ui.viewmodel.StudioMainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendRadarScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit
) {
    val state by toolsVm.trendRadarState.collectAsState()
    val alertsEnabled by toolsVm.trendAlertsEnabled.collectAsState()
    var platform by remember { mutableStateOf("TikTok") }
    var timeframe by remember { mutableStateOf("Daily") }
    var region by remember { mutableStateOf("United States") }
    var niche by remember { mutableStateOf(brandVoice.niche) }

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
                    title = "Trend Radar",
                    subtitle = "Legitimate Google Trends RSS signals + Gemini AI format synthesis (Elite • 2 credits)"
                )
            }

            if (profile.tier != SubscriptionTier.ELITE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Elite", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Platform", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("TikTok", "Instagram", "YouTube Shorts", "Facebook", "Pinterest").forEach {
                                FilterChip(selected = platform == it, onClick = { platform = it }, label = { Text(it) })
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Daily", "Weekly").forEach { tf ->
                                FilterChip(selected = timeframe == tf, onClick = { timeframe = tf }, label = { Text(tf) })
                            }
                        }

                        Text("Region", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("United States", "United Kingdom", "Canada", "Australia", "Global").forEach {
                                FilterChip(selected = region == it, onClick = { region = it }, label = { Text(it) })
                            }
                        }

                        OutlinedTextField(
                            value = niche,
                            onValueChange = { niche = it },
                            label = { Text("Niche filter") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ChampagneGold)
                                Text("Trend Alerts", style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                            }
                            Switch(checked = alertsEnabled, onCheckedChange = { toolsVm.toggleTrendAlerts(it) })
                        }

                        Button(
                            onClick = { toolsVm.loadTrendRadar(platform, timeframe, region, niche, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("trend_scan_btn")
                        ) {
                            Icon(Icons.Default.Explore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Scan $timeframe Trends")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Checking live Google Trends RSS and synthesizing $platform formats...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val out = ui.data
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = if (out.liveFeed.isLiveAvailable) "LIVE FEED CONNECTED" else "LIVE FEED UNAVAILABLE • AI SYNTHESIS",
                                    isPositive = out.liveFeed.isLiveAvailable
                                )
                                Text(out.liveFeed.statusNotice, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                if (out.liveFeed.signals.isNotEmpty()) {
                                    Text(
                                        "Live Topics: " + out.liveFeed.signals.take(6).joinToString(" • ") { it.title },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneGold
                                    )
                                }
                            }
                        }
                    }
                    items(out.trends) { item ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.topic, style = MaterialTheme.typography.titleMedium, color = WarmIvory, modifier = Modifier.weight(1f))
                                    GoldBadge("Relevance ${item.relevanceScore}%")
                                }
                                Text("Format: ${item.formatIdea}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                                Text(item.whyTrending, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Hook Starter: \"${item.hookStarter}\"", style = MaterialTheme.typography.bodyMedium, color = HotPink)
                                Text(item.hashtags.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = WarmIvory)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
fun BrandVoiceScreen(
    brandVoice: BrandVoiceProfile?,
    mainVm: StudioMainViewModel
) {
    var brandName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var niche by remember { mutableStateOf("") }
    var targetAudience by remember { mutableStateOf("") }
    var brandColors by remember { mutableStateOf("Hot Pink, Deep Magenta, Champagne Gold, Black, Warm Ivory") }
    var toneOfVoice by remember { mutableStateOf("") }
    var signaturePhrases by remember { mutableStateOf("") }
    var productsServices by remember { mutableStateOf("") }

    LaunchedEffect(brandVoice) {
        if (brandVoice != null) {
            brandName = brandVoice.brandName
            description = brandVoice.businessDescription
            niche = brandVoice.niche
            targetAudience = brandVoice.targetAudience
            if (brandVoice.brandColors.isNotBlank()) brandColors = brandVoice.brandColors
            toneOfVoice = brandVoice.toneOfVoice
            signaturePhrases = brandVoice.signaturePhrases
            productsServices = brandVoice.productsServices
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
                    title = "Brand Voice AI",
                    subtitle = "Save your creator identity so every hook, script, caption, and coach reply sounds unmistakably like you"
                )
            }

            item {
                LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = brandName,
                            onValueChange = { brandName = it },
                            label = { Text("Brand Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("brand_name_input")
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Business Description") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = niche,
                            onValueChange = { niche = it },
                            label = { Text("Niche") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = targetAudience,
                            onValueChange = { targetAudience = it },
                            label = { Text("Target Audience") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = brandColors,
                            onValueChange = { brandColors = it },
                            label = { Text("Brand Colors") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = toneOfVoice,
                            onValueChange = { toneOfVoice = it },
                            label = { Text("Tone of Voice (e.g. Bold, luxury, faith-driven, warm)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = signaturePhrases,
                            onValueChange = { signaturePhrases = it },
                            label = { Text("Signature Phrases / Catchphrases") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = productsServices,
                            onValueChange = { productsServices = it },
                            label = { Text("Products & Services") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                mainVm.saveBrandVoice(
                                    BrandVoiceProfile(
                                        brandName = brandName.trim(),
                                        businessDescription = description.trim(),
                                        niche = niche.trim(),
                                        targetAudience = targetAudience.trim(),
                                        brandColors = brandColors.trim(),
                                        toneOfVoice = toneOfVoice.trim(),
                                        signaturePhrases = signaturePhrases.trim(),
                                        productsServices = productsServices.trim()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("brand_save_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save Brand Voice Identity")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompetitorIntelScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit
) {
    val state by toolsVm.competitorState.collectAsState()
    var publicUrl by remember { mutableStateOf("") }
    var observations by remember { mutableStateOf("") }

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
                    title = "Competitor Intelligence",
                    subtitle = "Analyze public links ethically without accessing private accounts or bypassing restrictions (Elite • 2 credits)"
                )
            }

            if (profile.tier != SubscriptionTier.ELITE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Elite", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = publicUrl,
                            onValueChange = { publicUrl = it },
                            label = { Text("Public Video or Post URL") },
                            placeholder = { Text("https://www.youtube.com/shorts/...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("competitor_url_input")
                        )
                        OutlinedTextField(
                            value = observations,
                            onValueChange = { observations = it },
                            label = { Text("Public caption / hook / visible engagement notes") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { toolsVm.analyzeCompetitor(publicUrl, observations, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("competitor_analyze_btn")
                        ) {
                            Icon(Icons.Default.TravelExplore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyze Public Content")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Inspecting public metadata and building original competing angles...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val out = ui.data
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = if (out.linkMeta.isPublicMetadataFetched) "PUBLIC METADATA RETRIEVED" else "RESTRICTED METADATA • CONTEXT MODE",
                                    isPositive = out.linkMeta.isPublicMetadataFetched
                                )
                                Text(out.linkMeta.statusNotice, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                if (out.linkMeta.title.isNotBlank()) {
                                    Text("Title: ${out.linkMeta.title}", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                }
                            }
                        }
                    }
                    item {
                        val a = out.analysis
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Detected Theme: ${a.detectedTheme}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                Text("Opening Hooks Used", style = MaterialTheme.typography.titleSmall, color = HotPink)
                                a.openingHooksUsed.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = WarmIvory) }
                                Text("Video Structure", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(a.videoStructureBreakdown, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Posting Patterns", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(a.postingPatternNotes, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Engagement Signals", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(a.engagementSignalsNote, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Original Competing Content Opportunities", style = MaterialTheme.typography.titleSmall, color = HotPink)
                                a.originalCompetingAngles.forEachIndexed { idx, angle ->
                                    Text("${idx + 1}. $angle", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentCalendarScreen(
    mainVm: StudioMainViewModel,
    entries: List<ContentCalendarEntry>
) {
    val genState by mainVm.calendarGenState.collectAsState()
    var daysCount by remember { mutableIntStateOf(7) }
    var platform by remember { mutableStateOf("TikTok & Reels") }
    var goal by remember { mutableStateOf("Grow loyal followers & drive studio offers") }
    var startDate by remember { mutableStateOf("2026-12-08") }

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
                    title = "AI Content Calendar",
                    subtitle = "Personalized 7-day & 30-day planner with scripts, captions, hashtags, reminders & completion tracking"
                )
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = daysCount == 7, onClick = { daysCount = 7 }, label = { Text("7-Day Plan (2 cr)") })
                            FilterChip(selected = daysCount == 30, onClick = { daysCount = 30 }, label = { Text("30-Day Plan (Pro+ • 4 cr)") })
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("TikTok & Reels", "TikTok", "Instagram", "YouTube Shorts", "Facebook").forEach {
                                FilterChip(selected = platform == it, onClick = { platform = it }, label = { Text(it) })
                            }
                        }

                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = { Text("Start Date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = goal,
                            onValueChange = { goal = it },
                            label = { Text("Campaign Goal") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { mainVm.generateContentCalendar(daysCount, goal, platform, startDate) },
                            enabled = genState !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("calendar_generate_btn")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate $daysCount-Day Calendar")
                        }
                    }
                }
            }

            when (val ui = genState) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Building your $daysCount-day content calendar with scripts & hooks...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> item { GoldBadge(ui.data) }
                else -> Unit
            }

            if (entries.isNotEmpty()) {
                val doneCount = entries.count { it.completed }
                item {
                    GoldBadge("COMPLETED: $doneCount / ${entries.size} POSTS")
                }
                items(entries, key = { it.id }) { entry ->
                    LuxuryCard(highlighted = entry.completed, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = entry.completed,
                                        onCheckedChange = { checked ->
                                            mainVm.toggleCalendarEntry(entry, checked, entry.reminderEnabled)
                                        }
                                    )
                                    Column {
                                        Text("${entry.dayLabel} • ${entry.platform}", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                        Text(entry.scheduledDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Remind", style = MaterialTheme.typography.labelSmall)
                                    Spacer(Modifier.width(4.dp))
                                    Switch(
                                        checked = entry.reminderEnabled,
                                        onCheckedChange = { rem ->
                                            mainVm.toggleCalendarEntry(entry, entry.completed, rem)
                                        }
                                    )
                                }
                            }
                            Text(entry.topic, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                            if (entry.hook.isNotBlank()) {
                                Text("Hook: ${entry.hook}", style = MaterialTheme.typography.bodySmall, color = HotPink)
                            }
                            if (entry.script.isNotBlank()) {
                                Text("Script: ${entry.script}", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                            }
                            if (entry.caption.isNotBlank()) {
                                Text("Caption: ${entry.caption}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (entry.hashtags.isNotBlank()) {
                                Text(entry.hashtags, style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            }
                        }
                    }
                }
            }
        }
    }
}
