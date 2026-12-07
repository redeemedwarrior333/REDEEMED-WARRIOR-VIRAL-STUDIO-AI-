package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CreatorHistoryItem
import com.example.data.model.HistoryType
import com.example.data.model.UserProfile
import com.example.ui.components.GoldBadge
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.WeeklyGrowthChart
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarmIvory

object StudioRoutes {
    const val DASHBOARD = "dashboard"
    const val VIDEO_ANALYZER = "video_analyzer"
    const val HOOK_GENERATOR = "hook_generator"
    const val HOOK_SURGERY = "hook_surgery"
    const val SCRIPT_WRITER = "script_writer"
    const val TREND_RADAR = "trend_radar"
    const val BRAND_VOICE = "brand_voice"
    const val COMPETITOR_INTEL = "competitor_intel"
    const val CONTENT_CALENDAR = "content_calendar"
    const val CAPTION_GENERATOR = "caption_generator"
    const val COVER_PICKER = "cover_picker"
    const val VIRAL_COACH = "viral_coach"
    const val VIDEO_COMPARISON = "video_comparison"
    const val HISTORY = "history"
    const val SUBSCRIPTION = "subscription"
    const val ADMIN = "admin"
}

@Composable
fun DashboardScreen(
    profile: UserProfile,
    brandVoice: BrandVoiceProfile?,
    historyItems: List<CreatorHistoryItem>,
    onNavigate: (String) -> Unit
) {
    val recentAnalyses = historyItems.filter { it.type == "VIDEO_ANALYSIS" }.take(3)
    val brandLabel = brandVoice?.brandName?.takeIf { it.isNotBlank() } ?: "Set Brand Voice"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Welcome Hero Banner & Personalized AI Assistant CTA
            item {
                LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_studio_hero),
                            contentDescription = "Warrior Studio Hero",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            ObsidianBlack.copy(alpha = 0.25f),
                                            ObsidianBlack.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GoldBadge("${profile.tier.badge} • ${profile.aiCreditsRemaining} CREDITS")
                                GoldBadge(brandLabel)
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Welcome back, ${profile.displayName.split(" ").firstOrNull() ?: "Warrior"}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = WarmIvory
                            )
                            Text(
                                text = "Create. Analyze. Optimize. Go Viral.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneGold
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onNavigate(StudioRoutes.VIRAL_COACH) },
                                    colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                                    modifier = Modifier.testTag("dashboard_ask_coach_btn")
                                ) {
                                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ask AI Viral Coach")
                                }
                                OutlinedButton(
                                    onClick = { onNavigate(StudioRoutes.VIDEO_ANALYZER) },
                                    modifier = Modifier.testTag("dashboard_analyze_video_btn")
                                ) {
                                    Text("Analyze Video", color = WarmIvory)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Creator KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "Videos Analyzed",
                            value = "${profile.totalAnalyses}",
                            icon = Icons.Default.QueryStats,
                            accent = HotPink,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Avg Viral Score",
                            value = "${profile.averageScore}/100",
                            icon = Icons.Default.Star,
                            accent = ChampagneGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            title = "Creation Streak",
                            value = "${profile.streakDays} Days",
                            icon = Icons.Default.LocalFireDepartment,
                            accent = SuccessEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Saved Studio Items",
                            value = "${historyItems.size}",
                            icon = Icons.Default.History,
                            accent = ChampagneGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Weekly Growth Statistics
            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Weekly Growth Pulse",
                            subtitle = "Recent viral score trajectory across your latest analyses"
                        )
                        Spacer(Modifier.height(14.dp))
                        WeeklyGrowthChart(scores = profile.weeklyScores)
                    }
                }
            }

            // 4. Quick Access to All 12 Creator Tools + History, Plans & Admin
            item {
                SectionHeader(
                    title = "Creator Studio Suite",
                    subtitle = "Tap any AI tool to plan, score, or optimize your next viral post"
                )
                Spacer(Modifier.height(10.dp))
                val tools = buildList {
                    add(ToolShortcut("Video Analyzer", "Score 3s hook & pacing", Icons.Default.QueryStats, StudioRoutes.VIDEO_ANALYZER, "tool_video_analyzer"))
                    add(ToolShortcut("20 Hook Lab", "8 viral hook categories", Icons.Default.Bolt, StudioRoutes.HOOK_GENERATOR, "tool_hook_generator"))
                    add(ToolShortcut("Hook Surgery", "5 stronger rewrites", Icons.Default.ContentCut, StudioRoutes.HOOK_SURGERY, "tool_hook_surgery"))
                    add(ToolShortcut("Script Writer", "15s–90s beat scripts", Icons.Default.Description, StudioRoutes.SCRIPT_WRITER, "tool_script_writer"))
                    add(ToolShortcut("Trend Radar", "Rising formats & tags", Icons.Default.Explore, StudioRoutes.TREND_RADAR, "tool_trend_radar"))
                    add(ToolShortcut("Brand Voice AI", "Sync brand identity", Icons.Default.RecordVoiceOver, StudioRoutes.BRAND_VOICE, "tool_brand_voice"))
                    add(ToolShortcut("Competitor Intel", "Public link breakdown", Icons.Default.TravelExplore, StudioRoutes.COMPETITOR_INTEL, "tool_competitor_intel"))
                    add(ToolShortcut("Content Calendar", "7 & 30-day planner", Icons.Default.CalendarMonth, StudioRoutes.CONTENT_CALENDAR, "tool_content_calendar"))
                    add(ToolShortcut("Captions & Tags", "5-platform copy sets", Icons.Default.Tag, StudioRoutes.CAPTION_GENERATOR, "tool_caption_generator"))
                    add(ToolShortcut("AI Cover Picker", "Score video frames", Icons.Default.PhotoCamera, StudioRoutes.COVER_PICKER, "tool_cover_picker"))
                    add(ToolShortcut("AI Viral Coach", "1:1 strategy chat", Icons.Default.Psychology, StudioRoutes.VIRAL_COACH, "tool_viral_coach"))
                    add(ToolShortcut("A/B Comparison", "Compare 2 videos", Icons.Default.Compare, StudioRoutes.VIDEO_COMPARISON, "tool_video_comparison"))
                    add(ToolShortcut("Creator History", "Search, edit & export", Icons.Default.History, StudioRoutes.HISTORY, "tool_history"))
                    add(ToolShortcut("Plans & Support", "Tiers, credits & help", Icons.Default.WorkspacePremium, StudioRoutes.SUBSCRIPTION, "tool_subscription"))
                    if (profile.isAdminRole) {
                        add(ToolShortcut("Owner Admin", "Users, revenue & logs", Icons.Default.AdminPanelSettings, StudioRoutes.ADMIN, "tool_admin"))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tools.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tool ->
                                LuxuryCard(
                                    onClick = { onNavigate(tool.route) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(tool.testTag)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(DeepMagenta.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = tool.title,
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tool.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = WarmIvory,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = tool.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 5. Recent Video Analysis Preview
            item {
                SectionHeader(
                    title = "Recent Video Analyses",
                    subtitle = "Latest AI virality breakdowns",
                    trailing = {
                        OutlinedButton(onClick = { onNavigate(StudioRoutes.HISTORY) }) {
                            Text("All", color = ChampagneGold)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                if (recentAnalyses.isEmpty()) {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = HotPink)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "No video analyses yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory
                            )
                            Text(
                                "Upload your first short-form clip in Video Analyzer to unlock viral scoring and timestamped edit tips.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentAnalyses.forEach { item ->
                            LuxuryCard(
                                onClick = { onNavigate(StudioRoutes.HISTORY) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = WarmIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.platform} • ${HistoryType.fromRaw(item.type).label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    GoldBadge("${item.score}/100")
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class ToolShortcut(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String,
    val testTag: String
)

@Composable
private fun StatTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    LuxuryCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
        }
    }
}
