package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.example.ui.components.ScoreRingGauge
import com.example.ui.components.SectionHeader
import com.example.ui.components.TierLockNotice
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.PlumOutline
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ActionUiState
import com.example.ui.viewmodel.CreatorToolsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoAnalyzerScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit
) {
    val context = LocalContext.current
    val selectedVideo by toolsVm.selectedVideo.collectAsState()
    val state by toolsVm.viralityState.collectAsState()

    var publicLink by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("TikTok") }
    var notes by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { toolsVm.loadVideoForAnalyzer(context, it) }
    }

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
                    title = "AI Video Virality Analyzer",
                    subtitle = "Upload a video via Photo Picker or submit a supported public link (3 credits)"
                )
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepMagenta),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("analyzer_pick_video_btn")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (selectedVideo == null) "Upload Video" else "Change Video")
                            }
                            if (selectedVideo != null) {
                                OutlinedButton(onClick = { toolsVm.clearAnalyzerVideo() }) {
                                    Text("Clear", color = ChampagneGold)
                                }
                            }
                        }

                        selectedVideo?.let { vid ->
                            GoldBadge("${vid.displayName} • ${vid.formattedDuration} • ${vid.resolutionLabel}")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(vid.frames) { idx, bmp ->
                                    val sec = vid.frameTimestampsSec.getOrNull(idx) ?: 0.0
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Frame at ${sec}s",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 76.dp, height = 112.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Text("${String.format("%.1f", sec)}s", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = publicLink,
                            onValueChange = { publicLink = it },
                            label = { Text("Or paste supported public video link") },
                            placeholder = { Text("https://www.tiktok.com/... or YouTube Shorts link") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analyzer_public_link_input")
                        )

                        Text("Target Platform", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("TikTok", "Instagram Reels", "YouTube Shorts", "Facebook", "Pinterest").forEach { plat ->
                                FilterChip(
                                    selected = platform == plat,
                                    onClick = { platform = plat },
                                    label = { Text(plat) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Spoken hook / transcript / goal (optional)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                toolsVm.runVideoViralityAnalysis(
                                    publicLink = publicLink,
                                    platform = platform,
                                    creatorNotes = notes,
                                    profile = profile,
                                    config = config,
                                    brandVoice = brandVoice
                                )
                            },
                            enabled = state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("analyzer_run_btn")
                        ) {
                            Icon(Icons.Default.QueryStats, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyze Virality Potential")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> {
                    item { LoadingGlowCard("Inspecting opening 3-second hook, pacing, visuals, and retention...") }
                }
                is ActionUiState.Error -> {
                    item {
                        ErrorBannerCard(ui.message)
                        if (ui.message.contains("Upgrade", ignoreCase = true) || ui.message.contains("credits", ignoreCase = true)) {
                            Spacer(Modifier.height(8.dp))
                            TierLockNotice("Warrior Creator Pro", onUpgradeClick)
                        }
                    }
                }
                is ActionUiState.Success -> {
                    val res = ui.data
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ScoreRingGauge(score = res.overallViralScore, label = "VIRAL SCORE", size = 122.dp)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(min = 140.dp)) {
                                        MiniScoreBar("3s Hook", res.hookScore)
                                        MiniScoreBar("Engagement", res.engagementScore)
                                        MiniScoreBar("Quality", res.contentQualityScore)
                                    }
                                }

                                CopyAndShareRow(
                                    copyText = buildString {
                                        appendLine("Viral Score: ${res.overallViralScore}/100 (Hook ${res.hookScore}, Engagement ${res.engagementScore}, Quality ${res.contentQualityScore})")
                                        appendLine("\n3s Hook: ${res.openingThreeSecondHook}")
                                        appendLine("\nRetention: ${res.retentionAnalysis}")
                                        appendLine("\nImprovements:\n- ${res.suggestedImprovements.joinToString("\n- ")}")
                                        appendLine("\n${res.uncertaintyDisclaimer}")
                                    },
                                    shareTitle = "Redeemed Warrior Video Virality Report"
                                )
                            }
                        }
                    }

                    item {
                        AnalysisDetailCard("Opening 3-Second Hook", res.openingThreeSecondHook)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Pacing & Editing", res.pacingAndEditing)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Storytelling Quality", res.storytellingQuality)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Engagement Potential", res.audienceEngagementPotential)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Visual Quality & Framing", res.visualQuality)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Audio & Messaging", res.audioAndMessaging)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("CTA Effectiveness", res.ctaEffectiveness)
                        Spacer(Modifier.height(10.dp))
                        AnalysisDetailCard("Retention Opportunities", res.retentionAnalysis)
                    }

                    if (res.timestampedEdits.isNotEmpty()) {
                        item {
                            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Timestamped Editing Recommendations", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                    res.timestampedEdits.forEach { tip ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            GoldBadge(tip.timestamp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tip.action, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                                Text(tip.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Suggested Improvements", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                res.suggestedImprovements.forEachIndexed { i, imp ->
                                    Text("${i + 1}. $imp", style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                                }
                            }
                        }
                    }

                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Estimated Performance Scenarios", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                Text("Conservative: ${res.conservativeScenario}", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Baseline: ${res.baselineScenario}", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Text("Breakout Potential: ${res.breakoutScenario}", style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Uncertainty Disclaimer: ${res.uncertaintyDisclaimer}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarningAmber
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

@Composable
private fun MiniScoreBar(label: String, score: Int) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = WarmIvory)
            Text("$score", style = MaterialTheme.typography.labelMedium, color = ChampagneGold)
        }
        Spacer(Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 100) / 100f) },
            color = HotPink,
            trackColor = PlumOutline,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
private fun AnalysisDetailCard(title: String, body: String) {
    if (body.isBlank()) return
    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
        }
    }
}

@Composable
fun CoverPickerScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit
) {
    val context = LocalContext.current
    val coverVideo by toolsVm.coverVideo.collectAsState()
    val state by toolsVm.coverPickerState.collectAsState()
    val saveNotice by toolsVm.coverSaveNotice.collectAsState()
    var videoTopic by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { toolsVm.loadVideoForCoverPicker(context, it) }
    }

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
                    title = "AI Cover Picker",
                    subtitle = "Extract frames and score facial expression, composition, readability, clarity & curiosity (Elite • 2 credits)"
                )
            }

            if (profile.tier != SubscriptionTier.ELITE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Elite", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepMagenta),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cover_pick_video_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (coverVideo == null) "Select Video for Frame Extraction" else "Change Video (${coverVideo!!.displayName})")
                        }

                        OutlinedTextField(
                            value = videoTopic,
                            onValueChange = { videoTopic = it },
                            label = { Text("Video topic / cover headline idea (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { toolsVm.evaluateCoverFrames(videoTopic, profile, config, brandVoice) },
                            enabled = coverVideo != null && state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cover_analyze_btn")
                        ) {
                            Text("Score Extracted Cover Frames")
                        }
                    }
                }
            }

            if (saveNotice != null) {
                item { GoldBadge(saveNotice!!) }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Scoring extracted video frames for CTR & visual clarity...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val res = ui.data
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GoldBadge("TOP COVER PICK: FRAME #${res.recommendedFrameIndex + 1}")
                                Text(res.summaryRecommendation, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                            }
                        }
                    }
                    val frames = coverVideo?.frames.orEmpty()
                    itemsIndexed(res.evaluations) { _, eval ->
                        val bmp = frames.getOrNull(eval.frameIndex)
                        val isWinner = eval.frameIndex == res.recommendedFrameIndex
                        LuxuryCard(highlighted = isWinner, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Candidate Cover ${eval.frameIndex + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 132.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("Frame #${eval.frameIndex + 1}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                                        GoldBadge("${eval.overallScore}/100")
                                    }
                                    if (isWinner) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessEmerald, modifier = Modifier.size(16.dp))
                                            Text("Recommended Cover", style = MaterialTheme.typography.labelMedium, color = SuccessEmerald)
                                        }
                                    }
                                    Text(
                                        "Expression ${eval.facialExpressionScore} • Comp ${eval.compositionScore} • Readability ${eval.readabilityScore} • Clarity ${eval.visualClarityScore} • Curiosity ${eval.curiosityScore}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (eval.overlayTextSuggestion.isNotBlank()) {
                                        Text("Overlay Text: \"${eval.overlayTextSuggestion}\"", style = MaterialTheme.typography.titleSmall, color = HotPink)
                                    }
                                    Text(eval.rationale, style = MaterialTheme.typography.bodySmall, color = WarmIvory)
                                    if (bmp != null) {
                                        OutlinedButton(
                                            onClick = { toolsVm.saveSelectedCover(context, bmp, "cover_frame_${eval.frameIndex + 1}") },
                                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampagneGold)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Save Cover", color = ChampagneGold)
                                        }
                                    }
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

@Composable
fun VideoComparisonScreen(
    toolsVm: CreatorToolsViewModel,
    profile: UserProfile,
    config: StudioConfig,
    brandVoice: BrandVoiceProfile,
    onUpgradeClick: () -> Unit
) {
    val context = LocalContext.current
    val videoA by toolsVm.compareVideoA.collectAsState()
    val videoB by toolsVm.compareVideoB.collectAsState()
    val state by toolsVm.comparisonState.collectAsState()

    val pickerA = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { toolsVm.loadComparisonVideo(context, true, it) }
    }
    val pickerB = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { toolsVm.loadComparisonVideo(context, false, it) }
    }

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
                    title = "A/B Video Comparison",
                    subtitle = "Upload two videos to compare hooks, pacing, storytelling, visuals, CTAs & engagement (Elite • 3 credits)"
                )
            }

            if (profile.tier != SubscriptionTier.ELITE && !profile.isAdminRole) {
                item { TierLockNotice("Warrior Creator Elite", onUpgradeClick) }
            }

            item {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { pickerA.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("compare_pick_a_btn")
                            ) {
                                Text(videoA?.displayName?.take(18) ?: "Upload Video A", color = ChampagneGold)
                            }
                            OutlinedButton(
                                onClick = { pickerB.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("compare_pick_b_btn")
                            ) {
                                Text(videoB?.displayName?.take(18) ?: "Upload Video B", color = HotPink)
                            }
                        }

                        if (videoA != null || videoB != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Video A: ${videoA?.formattedDuration ?: "Not set"}", style = MaterialTheme.typography.labelMedium)
                                    videoA?.frames?.firstOrNull()?.let { bmp ->
                                        Spacer(Modifier.height(6.dp))
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Video A Preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Video B: ${videoB?.formattedDuration ?: "Not set"}", style = MaterialTheme.typography.labelMedium)
                                    videoB?.frames?.firstOrNull()?.let { bmp ->
                                        Spacer(Modifier.height(6.dp))
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Video B Preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { toolsVm.runVideoComparison(profile, config, brandVoice) },
                            enabled = videoA != null && videoB != null && state !is ActionUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = HotPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compare_run_btn")
                        ) {
                            Icon(Icons.Default.Compare, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Compare Videos")
                        }
                    }
                }
            }

            when (val ui = state) {
                is ActionUiState.Loading -> item { LoadingGlowCard("Comparing hooks, pacing, visual clarity, and CTAs...") }
                is ActionUiState.Error -> item { ErrorBannerCard(ui.message) }
                is ActionUiState.Success -> {
                    val c = ui.data
                    item {
                        LuxuryCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                GoldBadge("WINNER: ${c.winnerLabel}")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    ScoreRingGauge(score = c.videoAScore, label = "VIDEO A", size = 96.dp)
                                    ScoreRingGauge(score = c.videoBScore, label = "VIDEO B", size = 96.dp)
                                }
                            }
                        }
                    }
                    item {
                        AnalysisDetailCard("Hooks Comparison", c.hooksComparison)
                        Spacer(Modifier.height(8.dp))
                        AnalysisDetailCard("Pacing & Editing", c.pacingComparison)
                        Spacer(Modifier.height(8.dp))
                        AnalysisDetailCard("Storytelling", c.storytellingComparison)
                        Spacer(Modifier.height(8.dp))
                        AnalysisDetailCard("Visual Presentation", c.visualComparison)
                        Spacer(Modifier.height(8.dp))
                        AnalysisDetailCard("CTAs & Engagement Potential", "${c.ctaComparison}\n\n${c.engagementComparison}")
                    }
                    item {
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Video A Strengths & Weaknesses", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)
                                c.videoAStrengths.forEach { Text("+ $it", style = MaterialTheme.typography.bodySmall, color = SuccessEmerald) }
                                c.videoAWeaknesses.forEach { Text("- $it", style = MaterialTheme.typography.bodySmall, color = WarningAmber) }
                                Spacer(Modifier.height(6.dp))
                                Text("Video B Strengths & Weaknesses", style = MaterialTheme.typography.titleSmall, color = HotPink)
                                c.videoBStrengths.forEach { Text("+ $it", style = MaterialTheme.typography.bodySmall, color = SuccessEmerald) }
                                c.videoBWeaknesses.forEach { Text("- $it", style = MaterialTheme.typography.bodySmall, color = WarningAmber) }
                                Spacer(Modifier.height(6.dp))
                                Text("Top Suggested Improvements", style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                c.topImprovements.forEachIndexed { idx, tip -> Text("${idx + 1}. $tip", style = MaterialTheme.typography.bodySmall, color = WarmIvory) }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
