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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.UserProfile
import com.example.ui.components.CopyAndShareRow
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GoldBadge
import com.example.ui.components.LoadingGlowCard
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TierLockNotice
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.HotPink
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.ActionUiState
import com.example.ui.viewmodel.CreatorToolsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HookGeneratorScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onShowBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val state by toolsVm.hooksState.collectAsState()
    var nicheOrTopic by remember { mutableStateOf("") }
    var focusCategory by remember { mutableStateOf("All 8 Categories") }
    var filterCategory by remember { mutableStateOf("All") }

    val categories = listOf(
        "All 8 Categories", "Curiosity", "Storytelling", "Emotional",
        "Controversial-but-Respectful", "Educational", "Funny", "Sales", "Personal Experience"
    )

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
                    title = "AI Hook Generator",
                    subtitle = "Generate 20 scroll-stopping hooks across 8 viral psychology categories (1 credit)"
                )
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = nicheOrTopic,
                            onValueChange = { nicheOrTopic = it },
                            label = { Text("Niche, topic, or offer") },
                            placeholder = { Text("e.g., Christian women entrepreneurs scaling digital products") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hook_topic_input")
                        )

                        Text("Primary Hook Category Emphasis", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = focusCategory == cat,
                                    onClick = { focusCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }

                        Button(
                            onClick = { toolsVm.generate20Hooks(nicheOrTopic, focusCategory, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hook_generate_btn")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate 20 Viral Hooks")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Crafting 20 brand-synced hooks across 8 categories...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val allHooks = ui.data
                    val distinctCats = listOf("All") + allHooks.map { it.category }.distinct()
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            distinctCats.forEach { cat ->
                                FilterChip(
                                    selected = filterCategory == cat,
                                    onClick = { filterCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                    val visible = if (filterCategory == "All") allHooks else allHooks.filter { it.category == filterCategory }
                    items(visible) { hook ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GoldBadge(hook.category)
                                    Row {
                                        IconButton(onClick = {
                                            copyTextToClipboard(context, "Hook", hook.hookText)
                                            onShowBanner("Hook copied to clipboard.")
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy hook", tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            toolsVm.saveSingleFavoriteHook(hook)
                                            onShowBanner("Hook saved to Favorites.")
                                        }) {
                                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Favorite hook", tint = HotPink, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(hook.hookText, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                if (hook.angleTip.isNotBlank()) {
                                    Text("Delivery Tip: ${hook.angleTip}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun HookSurgeryScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit,
    onShowBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val state by toolsVm.hookSurgeryState.collectAsState()
    var originalHook by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("TikTok") }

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
                    title = "Hook Surgery",
                    subtitle = "Paste a weak opening line and get 5 stronger rewrites with attention psychology (Pro • 1 credit)"
                )
            }

            if (profile.tier == SubscriptionTier.FREE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Pro", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = originalHook,
                            onValueChange = { originalHook = it },
                            label = { Text("Paste your current opening line") },
                            placeholder = { Text("e.g., Hey guys, today I want to talk about 3 tips for content...") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("surgery_hook_input")
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("TikTok", "Instagram Reels", "YouTube Shorts", "Facebook").forEach { plat ->
                                FilterChip(
                                    selected = platform == plat,
                                    onClick = { platform = plat },
                                    label = { Text(plat) }
                                )
                            }
                        }

                        Button(
                            onClick = { toolsVm.runHookSurgery(originalHook, platform, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("surgery_run_btn")
                        ) {
                            Icon(Icons.Default.ContentCut, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Perform Hook Surgery")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Engineering 5 high-retention opening rewrites...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    items(ui.data) { item ->
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GoldBadge(item.versionLabel)
                                    IconButton(onClick = {
                                        copyTextToClipboard(context, "Hook Rewrite", item.rewrittenHook)
                                        onShowBanner("Rewritten hook copied.")
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(item.rewrittenHook, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                Text("Why it captures attention: ${item.whyItWorks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun ScriptWriterScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onShowBanner: (String) -> Unit
) {
    val state by toolsVm.scriptState.collectAsState()
    var topic by remember { mutableStateOf("") }
    var durationSec by remember { mutableIntStateOf(30) }
    var platform by remember { mutableStateOf("TikTok") }
    var goal by remember { mutableStateOf("Maximize watch time & saves") }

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
                    title = "AI Script Writer",
                    subtitle = "15s, 30s, 60s & 90s scripts with hook, scene directions, dialogue, captions, transitions & CTA (2 credits)"
                )
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Video topic / offer") },
                            placeholder = { Text("e.g., How I batch 30 days of reels in 2 hours") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("script_topic_input")
                        )

                        Text("Duration", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60, 90).forEach { sec ->
                                FilterChip(
                                    selected = durationSec == sec,
                                    onClick = { durationSec = sec },
                                    label = { Text("${sec}s" + if (sec >= 60) " (Pro+)" else "") }
                                )
                            }
                        }

                        Text("Platform", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("TikTok", "Instagram Reels", "YouTube Shorts", "Facebook").forEach { plat ->
                                FilterChip(
                                    selected = platform == plat,
                                    onClick = { platform = plat },
                                    label = { Text(plat) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = goal,
                            onValueChange = { goal = it },
                            label = { Text("Conversion / growth goal") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { toolsVm.generateScript(topic, durationSec, platform, goal, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("script_generate_btn")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Write ${durationSec}s Script")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Writing beat-by-beat ${durationSec}s production script...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val s = ui.data
                    val exportBody = buildString {
                        appendLine("${s.title} (${s.durationLabel})")
                        appendLine("OPENING HOOK: ${s.openingHook}\n")
                        s.scenes.forEach { sc ->
                            appendLine("[${sc.timeRange}] ${sc.sceneDirection}")
                            appendLine("Spoken: ${sc.spokenDialogue}")
                            appendLine("On-Screen Caption: ${sc.onScreenCaption}")
                            appendLine("Transition: ${sc.transitionNote}\n")
                        }
                        appendLine("CTA: ${s.closingCta}")
                        appendLine("CAPTION & HASHTAGS: ${s.captionAndHashtags}")
                    }
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(s.title, style = MaterialTheme.typography.titleLarge, color = WarmIvory, modifier = Modifier.weight(1f))
                                    GoldBadge(s.durationLabel)
                                }
                                Text("Opening Hook", style = MaterialTheme.typography.labelMedium, color = HotPink)
                                Text(s.openingHook, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                CopyAndShareRow(
                                    copyText = exportBody,
                                    shareTitle = s.title,
                                    onCopied = { onShowBanner("Full script copied.") }
                                )
                            }
                        }
                    }
                    items(s.scenes) { scene ->
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GoldBadge(scene.timeRange)
                                Text("Scene: ${scene.sceneDirection}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                                Text("\"${scene.spokenDialogue}\"", style = MaterialTheme.typography.bodyLarge, color = WarmIvory)
                                Text("On-screen text: ${scene.onScreenCaption}", style = MaterialTheme.typography.bodySmall, color = HotPink)
                                Text("Transition: ${scene.transitionNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Closing CTA", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(s.closingCta, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                                Spacer(Modifier.height(4.dp))
                                Text("Caption & Hashtags", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(s.captionAndHashtags, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun CaptionGeneratorScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit,
    onShowBanner: (String) -> Unit
) {
    val state by toolsVm.captionState.collectAsState()
    var platform by remember { mutableStateOf("TikTok") }
    var videoSummary by remember { mutableStateOf("") }
    var ctaGoal by remember { mutableStateOf("Comment 'STUDIO' for the link") }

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
                    title = "AI Captions & Hashtags",
                    subtitle = "Tailored copy for TikTok, Instagram, Facebook, YouTube Shorts & Pinterest (Pro • 1 credit)"
                )
            }

            if (profile.tier == SubscriptionTier.FREE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Pro", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("TikTok", "Instagram", "Facebook", "YouTube Shorts", "Pinterest").forEach { plat ->
                                FilterChip(
                                    selected = platform == plat,
                                    onClick = { platform = plat },
                                    label = { Text(plat) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = videoSummary,
                            onValueChange = { videoSummary = it },
                            label = { Text("What is your video about?") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("caption_summary_input")
                        )

                        OutlinedTextField(
                            value = ctaGoal,
                            onValueChange = { ctaGoal = it },
                            label = { Text("Desired CTA") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { toolsVm.generateCaptionsAndHashtags(platform, videoSummary, ctaGoal, profile, config, brandVoice) },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("caption_generate_btn")
                        ) {
                            Icon(Icons.Default.Tag, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate $platform Captions")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Writing $platform captions and hashtag clusters...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val res = ui.data
                    val allTags = (res.broadHashtags + res.nicheHashtags).joinToString(" ")
                    val fullCopy = "${res.primaryCaption}\n\n${res.ctaLine}\n\n$allTags"
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                GoldBadge(res.platform)
                                Text("Primary Caption", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(res.primaryCaption, style = MaterialTheme.typography.bodyLarge, color = WarmIvory)
                                Text("Alternative Short Caption", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                Text(res.alternativeCaption, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                                Text("Broad Hashtags", style = MaterialTheme.typography.labelMedium, color = HotPink)
                                Text(res.broadHashtags.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Niche Hashtags", style = MaterialTheme.typography.labelMedium, color = HotPink)
                                Text(res.nicheHashtags.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                CopyAndShareRow(
                                    copyText = fullCopy,
                                    shareTitle = "${res.platform} Caption & Hashtags",
                                    onCopied = { onShowBanner("Caption & hashtags copied.") }
                                )
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
