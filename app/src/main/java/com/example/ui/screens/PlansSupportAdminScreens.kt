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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.SupportTicket
import com.example.data.model.TelemetryLog
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GoldBadge
import com.example.ui.components.LoadingGlowCard
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.HotPink
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.StudioMainViewModel
import java.util.Locale

@Composable
fun SubscriptionAndSettingsScreen(
    profile: UserProfile,
    config: StudioConfig,
    myTickets: List<SupportTicket>,
    mainVm: StudioMainViewModel,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    var supportSubject by remember { mutableStateOf("") }
    var supportMessage by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Creator Plans & Settings",
                    subtitle = "Manage your subscription tier, AI credits, privacy controls, and support"
                )
            }

            item {
                LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(profile.displayName, style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                            GoldBadge("${profile.tier.badge} PLAN")
                        }
                        Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "AI Credits: ${profile.aiCreditsRemaining} remaining • ${profile.aiCreditsUsed} used",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChampagneGold
                        )
                        if (profile.isAdminRole) {
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = onOpenAdmin,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepMagenta),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_admin_dashboard_btn")
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Owner Admin Dashboard")
                            }
                        }
                    }
                }
            }

            // 3 Subscription Levels
            item {
                TierPlanCard(
                    tier = SubscriptionTier.FREE,
                    priceUsd = config.freePriceUsd,
                    monthlyCredits = config.freeMonthlyCredits,
                    isCurrent = profile.tier == SubscriptionTier.FREE,
                    features = listOf(
                        "Video Virality Analyzer (limited credits)",
                        "Basic 20 Hook Generator",
                        "15s & 30s AI Script Writer",
                        "7-Day Content Planner"
                    ),
                    onSelect = { mainVm.selectSubscriptionTier(SubscriptionTier.FREE) }
                )
                Spacer(Modifier.height(10.dp))
                TierPlanCard(
                    tier = SubscriptionTier.PRO,
                    priceUsd = config.proPriceUsd,
                    monthlyCredits = config.proMonthlyCredits,
                    isCurrent = profile.tier == SubscriptionTier.PRO,
                    features = listOf(
                        "Expanded Video Virality Analyses",
                        "Full 15s–90s AI Script Writer",
                        "Hook Surgery (5 rewrites + psychology)",
                        "Brand Voice AI + Captions & Hashtags",
                        "30-Day AI Content Calendar & AI Viral Coach"
                    ),
                    onSelect = { mainVm.selectSubscriptionTier(SubscriptionTier.PRO) }
                )
                Spacer(Modifier.height(10.dp))
                TierPlanCard(
                    tier = SubscriptionTier.ELITE,
                    priceUsd = config.elitePriceUsd,
                    monthlyCredits = config.eliteMonthlyCredits,
                    isCurrent = profile.tier == SubscriptionTier.ELITE,
                    features = listOf(
                        "All Warrior Creator Pro features",
                        "A/B Video Comparison (2 videos)",
                        "Competitor Intelligence (public link analyzer)",
                        "Trend Radar + Live RSS Alerts",
                        "AI Cover Picker + Priority AI Processing"
                    ),
                    onSelect = { mainVm.selectSubscriptionTier(SubscriptionTier.ELITE) }
                )
            }

            // Privacy Controls
            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy & Usage Telemetry", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                            Text(
                                "Allow anonymized studio performance metrics to improve AI recommendations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = profile.privacyShareAnalytics,
                            onCheckedChange = { mainVm.updatePrivacy(it) }
                        )
                    }
                }
            }

            // Support Request Form
            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.SupportAgent, contentDescription = null, tint = ChampagneGold)
                            Text("Creator Support Center", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                        }
                        OutlinedTextField(
                            value = supportSubject,
                            onValueChange = { supportSubject = it },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = supportMessage,
                            onValueChange = { supportMessage = it },
                            label = { Text("How can our team help?") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                mainVm.submitSupportTicket(supportSubject, supportMessage)
                                supportSubject = ""
                                supportMessage = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Submit Support Ticket")
                        }

                        if (myTickets.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("My Recent Tickets", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                            myTickets.take(5).forEach { t ->
                                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(t.subject, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                            StatusPill(t.status, t.status == "RESOLVED")
                                        }
                                        Text(t.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (t.adminReply.isNotBlank()) {
                                            Text("Owner Reply: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = SuccessEmerald)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = ErrorCrimson)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = ErrorCrimson)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TierPlanCard(
    tier: SubscriptionTier,
    priceUsd: Double,
    monthlyCredits: Long,
    isCurrent: Boolean,
    features: List<String>,
    onSelect: () -> Unit
) {
    LuxuryCard(highlighted = isCurrent || tier == SubscriptionTier.ELITE, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ChampagneGold)
                    Text(tier.label, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                }
                GoldBadge(
                    if (priceUsd <= 0.0) "FREE" else String.format(Locale.US, "$%.2f/mo", priceUsd)
                )
            }
            Text("$monthlyCredits AI Credits / cycle", style = MaterialTheme.typography.labelMedium, color = HotPink)
            features.forEach { feat ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = SuccessEmerald, modifier = Modifier.height(16.dp))
                    Text(feat, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                }
            }
            Button(
                onClick = onSelect,
                enabled = !isCurrent,
                colors = ButtonDefaults.buttonColors(containerColor = if (isCurrent) DeepMagenta else HotPink),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_select_${tier.name.lowercase()}")
            ) {
                Text(if (isCurrent) "Active Plan" else "Switch to ${tier.label}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    adminVm: AdminViewModel,
    config: StudioConfig
) {
    val usersState by adminVm.allUsersState.collectAsState()
    val ticketsState by adminVm.allTicketsState.collectAsState()
    val telemetryState by adminVm.telemetryState.collectAsState()
    val toast by adminVm.adminToast.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Users", "Pricing & AI", "Support", "Logs")

    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Owner Admin Console",
                    subtitle = "Manage users, memberships, revenue, AI models, feature controls, support & error monitoring"
                )
            }

            if (toast != null) {
                item {
                    LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(toast!!, style = MaterialTheme.typography.bodySmall, color = SuccessEmerald)
                            TextButton(onClick = { adminVm.clearToast() }) { Text("OK") }
                        }
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label) }
                        )
                    }
                }
            }

            val users = (usersState as? DataUiState.Success)?.data.orEmpty()
            val tickets = (ticketsState as? DataUiState.Success)?.data.orEmpty()
            val logs = (telemetryState as? DataUiState.Success)?.data.orEmpty()

            when (selectedTab) {
                // 0: Revenue, Usage, Cost, Error Summary
                0 -> {
                    if (usersState is DataUiState.Loading) {
                        item { LoadingGlowCard("Loading studio telemetry...") }
                    } else if (usersState is DataUiState.Error) {
                        item { ErrorBannerCard((usersState as DataUiState.Error).message) }
                    } else {
                        val proCount = users.count { it.subscriptionTier == "PRO" }
                        val eliteCount = users.count { it.subscriptionTier == "ELITE" }
                        val estMrr = (proCount * config.proPriceUsd) + (eliteCount * config.elitePriceUsd)
                        val totalTokens = logs.sumOf { it.estimatedTokens }
                        val totalAiCost = logs.sumOf { it.estimatedCostUsd }
                        val errorCount = logs.count { it.status == "ERROR" }

                        item {
                            LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Subscription Revenue & Cost Overview", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                    Text("Estimated MRR: $${String.format(Locale.US, "%.2f", estMrr)}", style = MaterialTheme.typography.headlineMedium, color = SuccessEmerald)
                                    Text("Total Creators: ${users.size} (Pro: $proCount • Elite: $eliteCount)", style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                                    Text("Logged AI Requests: ${logs.size} • Est. Tokens: $totalTokens", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                    Text("Est. AI Processing Cost: $${String.format(Locale.US, "%.4f", totalAiCost)}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                                    Text("Monitored Errors: $errorCount • Open Support Tickets: ${tickets.count { it.status != "RESOLVED" }}", style = MaterialTheme.typography.bodySmall, color = if (errorCount > 0) ErrorCrimson else SuccessEmerald)
                                }
                            }
                        }
                    }
                }

                // 1: User & Membership & Credit Management
                1 -> {
                    items(users, key = { it.id }) { u ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${u.subscriptionTier} • ${u.aiCreditsRemaining} credits • ${u.accountStatus}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                }
                                OutlinedButton(onClick = { editingUser = u }) {
                                    Text("Manage", color = HotPink)
                                }
                            }
                        }
                    }
                }

                // 2: Configurable Prices, Credits, AI Models & Feature Controls
                2 -> {
                    item {
                        AdminConfigEditor(config = config, onSave = { adminVm.saveStudioConfig(it) })
                    }
                }

                // 3: Support Center
                3 -> {
                    if (tickets.isEmpty()) {
                        item { LuxuryCard(modifier = Modifier.fillMaxWidth()) { Text("No support tickets yet.", modifier = Modifier.padding(16.dp)) } }
                    } else {
                        items(tickets, key = { it.id }) { t ->
                            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(t.subject, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                        StatusPill(t.status, t.status == "RESOLVED")
                                    }
                                    Text("From: ${t.userEmail}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    Text(t.message, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                    if (t.adminReply.isNotBlank()) {
                                        Text("Reply: ${t.adminReply}", style = MaterialTheme.typography.bodySmall, color = SuccessEmerald)
                                    }
                                    OutlinedButton(onClick = { replyingTicket = t }) {
                                        Text("Reply / Update Status", color = HotPink)
                                    }
                                }
                            }
                        }
                    }
                }

                // 4: Usage Analytics & Error Monitoring
                4 -> {
                    items(logs, key = { it.id }) { log ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.feature} (${log.modelUsed})", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                    StatusPill(log.status, log.status == "SUCCESS")
                                }
                                Text(
                                    "Tokens: ${log.estimatedTokens} • Est Cost: $${String.format(Locale.US, "%.4f", log.estimatedCostUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold
                                )
                                if (log.errorMessage.isNotBlank()) {
                                    Text(log.errorMessage, style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingUser?.let { u ->
        var tier by remember(u.id) { mutableStateOf(u.subscriptionTier) }
        var credits by remember(u.id) { mutableStateOf(u.aiCreditsRemaining.toString()) }
        var status by remember(u.id) { mutableStateOf(u.accountStatus) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Manage ${u.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("FREE", "PRO", "ELITE").forEach { t ->
                            FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(
                        value = credits,
                        onValueChange = { credits = it.filter { ch -> ch.isDigit() } },
                        label = { Text("AI Credits Remaining") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ACTIVE", "SUSPENDED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        adminVm.updateUserMembership(u.id, tier, credits.toLongOrNull() ?: u.aiCreditsRemaining, status)
                        editingUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingUser = null }) { Text("Cancel") } }
        )
    }

    replyingTicket?.let { t ->
        var status by remember(t.id) { mutableStateOf(t.status) }
        var reply by remember(t.id) { mutableStateOf(t.adminReply) }
        AlertDialog(
            onDismissRequest = { replyingTicket = null },
            title = { Text("Support: ${t.subject}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPEN", "IN_PROGRESS", "RESOLVED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    OutlinedTextField(
                        value = reply,
                        onValueChange = { reply = it },
                        label = { Text("Admin Reply") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        adminVm.replyTicket(t.id, status, reply.trim())
                        replyingTicket = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPink)
                ) { Text("Update Ticket") }
            },
            dismissButton = { TextButton(onClick = { replyingTicket = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminConfigEditor(
    config: StudioConfig,
    onSave: (StudioConfig) -> Unit
) {
    var proPrice by remember { mutableStateOf(config.proPriceUsd.toString()) }
    var elitePrice by remember { mutableStateOf(config.elitePriceUsd.toString()) }
    var freeCredits by remember { mutableStateOf(config.freeMonthlyCredits.toString()) }
    var proCredits by remember { mutableStateOf(config.proMonthlyCredits.toString()) }
    var eliteCredits by remember { mutableStateOf(config.eliteMonthlyCredits.toString()) }
    var primaryModel by remember { mutableStateOf(config.primaryAiModel) }
    var fallbackModel by remember { mutableStateOf(config.fallbackAiModel) }
    var trendRadar by remember { mutableStateOf(config.trendRadarEnabled) }
    var competitor by remember { mutableStateOf(config.competitorIntelEnabled) }
    var coverPicker by remember { mutableStateOf(config.coverPickerEnabled) }
    var comparison by remember { mutableStateOf(config.videoComparisonEnabled) }
    var maintenance by remember { mutableStateOf(config.maintenanceMode) }

    LaunchedEffect(config) {
        proPrice = config.proPriceUsd.toString()
        elitePrice = config.elitePriceUsd.toString()
        freeCredits = config.freeMonthlyCredits.toString()
        proCredits = config.proMonthlyCredits.toString()
        eliteCredits = config.eliteMonthlyCredits.toString()
        primaryModel = config.primaryAiModel
        fallbackModel = config.fallbackAiModel
        trendRadar = config.trendRadarEnabled
        competitor = config.competitorIntelEnabled
        coverPicker = config.coverPickerEnabled
        comparison = config.videoComparisonEnabled
        maintenance = config.maintenanceMode
    }

    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Subscription Pricing & Credit Limits", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = proPrice, onValueChange = { proPrice = it }, label = { Text("Pro Price ($)") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(value = elitePrice, onValueChange = { elitePrice = it }, label = { Text("Elite Price ($)") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = freeCredits, onValueChange = { freeCredits = it }, label = { Text("Free Cr") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(value = proCredits, onValueChange = { proCredits = it }, label = { Text("Pro Cr") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(value = eliteCredits, onValueChange = { eliteCredits = it }, label = { Text("Elite Cr") }, modifier = Modifier.weight(1f), singleLine = true)
            }

            Text("AI Model Configuration", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-4-argon").forEach { m ->
                    FilterChip(selected = primaryModel == m, onClick = { primaryModel = m }, label = { Text(m) })
                }
            }
            OutlinedTextField(value = fallbackModel, onValueChange = { fallbackModel = it }, label = { Text("Fallback AI Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Feature Controls", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
            FeatureToggleRow("Trend Radar", trendRadar) { trendRadar = it }
            FeatureToggleRow("Competitor Intelligence", competitor) { competitor = it }
            FeatureToggleRow("AI Cover Picker", coverPicker) { coverPicker = it }
            FeatureToggleRow("Video Comparison", comparison) { comparison = it }
            FeatureToggleRow("Maintenance Mode (Lock Non-Admins)", maintenance) { maintenance = it }

            Button(
                onClick = {
                    onSave(
                        config.copy(
                            proPriceUsd = proPrice.toDoubleOrNull() ?: config.proPriceUsd,
                            elitePriceUsd = elitePrice.toDoubleOrNull() ?: config.elitePriceUsd,
                            freeMonthlyCredits = freeCredits.toLongOrNull() ?: config.freeMonthlyCredits,
                            proMonthlyCredits = proCredits.toLongOrNull() ?: config.proMonthlyCredits,
                            eliteMonthlyCredits = eliteCredits.toLongOrNull() ?: config.eliteMonthlyCredits,
                            primaryAiModel = primaryModel.trim(),
                            fallbackAiModel = fallbackModel.trim(),
                            trendRadarEnabled = trendRadar,
                            competitorIntelEnabled = competitor,
                            coverPickerEnabled = coverPicker,
                            videoComparisonEnabled = comparison,
                            maintenanceMode = maintenance
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_save_config_btn")
            ) {
                Text("Save Studio Configuration")
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
