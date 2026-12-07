package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ExtractedVideoData
import com.example.core.LiveTrendFeedResult
import com.example.core.PublicLinkMetadata
import com.example.core.PublicTrendsAndLinkHelper
import com.example.core.VideoProcessingHelper
import com.example.data.ai.WarriorAiService
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CaptionAndHashtagResult
import com.example.data.model.CompetitorAnalysisResult
import com.example.data.model.CoverPickerResult
import com.example.data.model.CreatorHistoryItem
import com.example.data.model.GeneratedHookItem
import com.example.data.model.HookRewriteItem
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.TrendRadarItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoComparisonResult
import com.example.data.model.VideoScriptResult
import com.example.data.model.ViralityAnalysisResult
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TrendRadarOutput(
    val liveFeed: LiveTrendFeedResult,
    val trends: List<TrendRadarItem>
)

data class CompetitorOutput(
    val linkMeta: PublicLinkMetadata,
    val analysis: CompetitorAnalysisResult
)

class CreatorToolsViewModel(
    private val repository: StudioRepository,
    private val aiService: WarriorAiService,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "CreatorToolsVM"
    }

    // Video Analyzer
    private val _selectedVideo = MutableStateFlow<ExtractedVideoData?>(null)
    val selectedVideo: StateFlow<ExtractedVideoData?> = _selectedVideo.asStateFlow()

    private val _viralityState = MutableStateFlow<ActionUiState<ViralityAnalysisResult>>(ActionUiState.Idle)
    val viralityState: StateFlow<ActionUiState<ViralityAnalysisResult>> = _viralityState.asStateFlow()

    // Hook Generator
    private val _hooksState = MutableStateFlow<ActionUiState<List<GeneratedHookItem>>>(ActionUiState.Idle)
    val hooksState: StateFlow<ActionUiState<List<GeneratedHookItem>>> = _hooksState.asStateFlow()

    // Hook Surgery
    private val _hookSurgeryState = MutableStateFlow<ActionUiState<List<HookRewriteItem>>>(ActionUiState.Idle)
    val hookSurgeryState: StateFlow<ActionUiState<List<HookRewriteItem>>> = _hookSurgeryState.asStateFlow()

    // Script Writer
    private val _scriptState = MutableStateFlow<ActionUiState<VideoScriptResult>>(ActionUiState.Idle)
    val scriptState: StateFlow<ActionUiState<VideoScriptResult>> = _scriptState.asStateFlow()

    // Trend Radar
    private val _trendRadarState = MutableStateFlow<ActionUiState<TrendRadarOutput>>(ActionUiState.Idle)
    val trendRadarState: StateFlow<ActionUiState<TrendRadarOutput>> = _trendRadarState.asStateFlow()

    private val _trendAlertsEnabled = MutableStateFlow(false)
    val trendAlertsEnabled: StateFlow<Boolean> = _trendAlertsEnabled.asStateFlow()

    // Competitor Intel
    private val _competitorState = MutableStateFlow<ActionUiState<CompetitorOutput>>(ActionUiState.Idle)
    val competitorState: StateFlow<ActionUiState<CompetitorOutput>> = _competitorState.asStateFlow()

    // Caption & Hashtag Generator
    private val _captionState = MutableStateFlow<ActionUiState<CaptionAndHashtagResult>>(ActionUiState.Idle)
    val captionState: StateFlow<ActionUiState<CaptionAndHashtagResult>> = _captionState.asStateFlow()

    // Cover Picker
    private val _coverVideo = MutableStateFlow<ExtractedVideoData?>(null)
    val coverVideo: StateFlow<ExtractedVideoData?> = _coverVideo.asStateFlow()

    private val _coverPickerState = MutableStateFlow<ActionUiState<CoverPickerResult>>(ActionUiState.Idle)
    val coverPickerState: StateFlow<ActionUiState<CoverPickerResult>> = _coverPickerState.asStateFlow()

    private val _coverSaveNotice = MutableStateFlow<String?>(null)
    val coverSaveNotice: StateFlow<String?> = _coverSaveNotice.asStateFlow()

    // Video Comparison
    private val _compareVideoA = MutableStateFlow<ExtractedVideoData?>(null)
    val compareVideoA: StateFlow<ExtractedVideoData?> = _compareVideoA.asStateFlow()

    private val _compareVideoB = MutableStateFlow<ExtractedVideoData?>(null)
    val compareVideoB: StateFlow<ExtractedVideoData?> = _compareVideoB.asStateFlow()

    private val _comparisonState = MutableStateFlow<ActionUiState<VideoComparisonResult>>(ActionUiState.Idle)
    val comparisonState: StateFlow<ActionUiState<VideoComparisonResult>> = _comparisonState.asStateFlow()

    private fun checkGate(
        profile: UserProfile,
        config: StudioConfig,
        requiredTier: SubscriptionTier,
        creditCost: Long,
        featureFlagEnabled: Boolean = true,
        featureLabel: String = "This tool"
    ): String? {
        if (config.maintenanceMode && !profile.isAdminRole) {
            return "Studio AI is temporarily paused for owner maintenance."
        }
        if (!featureFlagEnabled && !profile.isAdminRole) {
            return "$featureLabel is currently disabled by the Studio Owner."
        }
        if (profile.accountStatus == "SUSPENDED" && !profile.isAdminRole) {
            return "Your creator account is suspended. Contact support."
        }
        if (profile.tier.ordinal < requiredTier.ordinal && !profile.isAdminRole) {
            return "$featureLabel requires ${requiredTier.label}. Upgrade in Plans to unlock."
        }
        if (profile.aiCreditsRemaining < creditCost && !profile.isAdminRole) {
            return "Insufficient AI credits ($creditCost required, ${profile.aiCreditsRemaining} remaining)."
        }
        return null
    }

    private suspend fun logAiFailure(feature: String, model: String, e: Exception) {
        repository.recordAiUsageAndStats(
            userId = currentUserId,
            creditCost = 0L,
            feature = feature,
            modelUsed = model,
            estimatedTokens = 0L,
            status = "ERROR",
            errorMessage = e.localizedMessage ?: e.toString()
        )
    }

    fun loadVideoForAnalyzer(context: Context, uri: Uri) {
        viewModelScope.launch {
            _viralityState.value = ActionUiState.Loading
            val res = VideoProcessingHelper.extractVideoFrames(context, uri, frameCount = 6, maxDimensionPx = 600)
            if (res.isSuccess) {
                _selectedVideo.value = res.getOrNull()
                _viralityState.value = ActionUiState.Idle
            } else {
                _viralityState.value = ActionUiState.Error(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to read video frames."
                )
            }
        }
    }

    fun clearAnalyzerVideo() {
        _selectedVideo.value = null
    }

    fun runVideoViralityAnalysis(
        publicLink: String,
        platform: String,
        creatorNotes: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        val gateError = checkGate(profile, config, SubscriptionTier.FREE, creditCost = 3L, featureLabel = "Video Virality Analyzer")
        if (gateError != null) {
            _viralityState.value = ActionUiState.Error(gateError)
            return
        }
        val video = _selectedVideo.value
        if (video == null && publicLink.isBlank()) {
            _viralityState.value = ActionUiState.Error("Upload a video or paste a supported public video link first.")
            return
        }

        viewModelScope.launch {
            _viralityState.value = ActionUiState.Loading
            try {
                val linkMeta = if (video == null && publicLink.isNotBlank()) {
                    PublicTrendsAndLinkHelper.fetchPublicLinkMetadata(publicLink)
                } else null

                val titleOrUrl = video?.displayName ?: publicLink.trim()
                val techSummary = if (video != null) {
                    "Duration ${video.formattedDuration}, Resolution ${video.resolutionLabel}, Bitrate ${video.bitrateKbps} kbps, ${video.frames.size} extracted keyframes."
                } else {
                    "Public link (${linkMeta?.platform ?: platform}). Metadata status: ${linkMeta?.statusNotice}. Title: ${linkMeta?.title} Author: ${linkMeta?.author} Description: ${linkMeta?.description}"
                }

                val aiRes = aiService.analyzeVideoVirality(
                    frames = video?.frames.orEmpty(),
                    frameTimestampsSec = video?.frameTimestampsSec.orEmpty(),
                    videoTitleOrUrl = titleOrUrl,
                    videoTechnicalSummary = techSummary,
                    platform = platform,
                    creatorNotes = creatorNotes,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                val analysis = aiRes.data
                _viralityState.value = ActionUiState.Success(analysis)

                val bodySummary = buildString {
                    appendLine("Overall Viral Score: ${analysis.overallViralScore}/100")
                    appendLine("Hook: ${analysis.hookScore}/100 | Engagement: ${analysis.engagementScore}/100 | Quality: ${analysis.contentQualityScore}/100")
                    appendLine("\n3-Second Hook:\n${analysis.openingThreeSecondHook}")
                    appendLine("\nRetention Analysis:\n${analysis.retentionAnalysis}")
                    appendLine("\nImprovements:\n${analysis.suggestedImprovements.joinToString("\n- ", prefix = "- ")}")
                    appendLine("\nDisclaimer: ${analysis.uncertaintyDisclaimer}")
                }
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "VIDEO_ANALYSIS",
                        title = titleOrUrl.take(100),
                        summary = "Overall ${analysis.overallViralScore}/100 • Hook ${analysis.hookScore}/100",
                        contentBody = bodySummary,
                        platform = platform,
                        score = analysis.overallViralScore.toLong()
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 3L,
                    newAnalysisScore = analysis.overallViralScore,
                    feature = "VIDEO_ANALYZER",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video analysis timed out", e)
                _viralityState.value = ActionUiState.Error("Analysis timed out. Try a shorter clip or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video analysis failed", e)
                logAiFailure("VIDEO_ANALYZER", config.primaryAiModel, e)
                _viralityState.value = ActionUiState.Error(e.localizedMessage ?: "Video analysis failed.")
            }
        }
    }

    fun generate20Hooks(
        nicheOrTopic: String,
        focusCategory: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        if (nicheOrTopic.isBlank()) {
            _hooksState.value = ActionUiState.Error("Enter your niche or video topic.")
            return
        }
        val gateError = checkGate(profile, config, SubscriptionTier.FREE, creditCost = 1L, featureLabel = "AI Hook Generator")
        if (gateError != null) {
            _hooksState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _hooksState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.generate20Hooks(
                    nicheOrTopic = nicheOrTopic.trim(),
                    focusCategory = focusCategory,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                _hooksState.value = ActionUiState.Success(aiRes.data)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "HOOK_SET",
                        title = "20 Hooks: ${nicheOrTopic.take(80)}",
                        summary = "${aiRes.data.size} hooks ($focusCategory)",
                        contentBody = aiRes.data.joinToString("\n\n") { "[${it.category}] ${it.hookText}\nTip: ${it.angleTip}" },
                        platform = "All Platforms",
                        score = 88L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 1L,
                    feature = "HOOK_GENERATOR",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _hooksState.value = ActionUiState.Error("Hook generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("HOOK_GENERATOR", config.primaryAiModel, e)
                _hooksState.value = ActionUiState.Error(e.localizedMessage ?: "Failed to generate hooks.")
            }
        }
    }

    fun saveSingleFavoriteHook(hook: GeneratedHookItem) {
        viewModelScope.launch {
            repository.saveHistoryItem(
                currentUserId,
                CreatorHistoryItem(
                    type = "HOOK_SET",
                    title = hook.hookText.take(100),
                    summary = "Favorite ${hook.category} Hook",
                    contentBody = "${hook.hookText}\n\nDelivery Tip: ${hook.angleTip}",
                    platform = "All Platforms",
                    score = 92L,
                    favorite = true
                )
            )
        }
    }

    fun runHookSurgery(
        originalHook: String,
        platform: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        if (originalHook.isBlank()) {
            _hookSurgeryState.value = ActionUiState.Error("Paste an opening line to perform Hook Surgery.")
            return
        }
        val gateError = checkGate(profile, config, SubscriptionTier.PRO, creditCost = 1L, featureLabel = "Hook Surgery")
        if (gateError != null) {
            _hookSurgeryState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _hookSurgeryState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.performHookSurgery(
                    originalHook = originalHook.trim(),
                    targetPlatform = platform,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                _hookSurgeryState.value = ActionUiState.Success(aiRes.data)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "HOOK_SURGERY",
                        title = "Hook Surgery: ${originalHook.take(70)}",
                        summary = "5 attention-engineered rewrites",
                        contentBody = "Original: $originalHook\n\n" + aiRes.data.joinToString("\n\n") {
                            "${it.versionLabel}: ${it.rewrittenHook}\nWhy it works: ${it.whyItWorks}"
                        },
                        platform = platform,
                        score = 90L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 1L,
                    feature = "HOOK_SURGERY",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _hookSurgeryState.value = ActionUiState.Error("Hook Surgery timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("HOOK_SURGERY", config.primaryAiModel, e)
                _hookSurgeryState.value = ActionUiState.Error(e.localizedMessage ?: "Hook Surgery failed.")
            }
        }
    }

    fun generateScript(
        topic: String,
        durationSeconds: Int,
        platform: String,
        goal: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        if (topic.isBlank()) {
            _scriptState.value = ActionUiState.Error("Enter a video topic for your script.")
            return
        }
        val requiredTier = if (durationSeconds >= 60) SubscriptionTier.PRO else SubscriptionTier.FREE
        val gateError = checkGate(profile, config, requiredTier, creditCost = 2L, featureLabel = "${durationSeconds}s AI Script Writer")
        if (gateError != null) {
            _scriptState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _scriptState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.generateScript(
                    topic = topic.trim(),
                    durationSeconds = durationSeconds,
                    platform = platform,
                    goal = goal,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                val script = aiRes.data
                _scriptState.value = ActionUiState.Success(script)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "SCRIPT",
                        title = script.title.ifBlank { topic }.take(100),
                        summary = "${durationSeconds}s $platform Script",
                        contentBody = buildString {
                            appendLine("HOOK: ${script.openingHook}\n")
                            script.scenes.forEach { s ->
                                appendLine("[${s.timeRange}] ${s.sceneDirection}")
                                appendLine("Dialogue: ${s.spokenDialogue}")
                                appendLine("Caption: ${s.onScreenCaption}")
                                appendLine("Transition: ${s.transitionNote}\n")
                            }
                            appendLine("CTA: ${script.closingCta}")
                            appendLine("POST CAPTION: ${script.captionAndHashtags}")
                        },
                        platform = platform,
                        score = 89L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 2L,
                    feature = "SCRIPT_WRITER",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _scriptState.value = ActionUiState.Error("Script generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("SCRIPT_WRITER", config.primaryAiModel, e)
                _scriptState.value = ActionUiState.Error(e.localizedMessage ?: "Script generation failed.")
            }
        }
    }

    fun toggleTrendAlerts(enabled: Boolean) {
        _trendAlertsEnabled.value = enabled
    }

    fun loadTrendRadar(
        platform: String,
        timeframe: String,
        region: String,
        niche: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        val gateError = checkGate(
            profile, config, SubscriptionTier.ELITE, creditCost = 2L,
            featureFlagEnabled = config.trendRadarEnabled, featureLabel = "Trend Radar"
        )
        if (gateError != null) {
            _trendRadarState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _trendRadarState.value = ActionUiState.Loading
            try {
                val liveFeed = PublicTrendsAndLinkHelper.fetchGoogleTrendsRss(region)
                val liveContext = if (liveFeed.isLiveAvailable) {
                    liveFeed.signals.joinToString("\n") { "- ${it.title} (${it.traffic}) ${it.relatedNews}" }
                } else {
                    "Live feed unavailable: ${liveFeed.statusNotice}"
                }

                val aiRes = aiService.generateTrendRadar(
                    platform = platform,
                    timeframe = timeframe,
                    region = region,
                    niche = niche,
                    liveSignalsContext = liveContext,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                _trendRadarState.value = ActionUiState.Success(TrendRadarOutput(liveFeed, aiRes.data))
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 2L,
                    feature = "TREND_RADAR",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _trendRadarState.value = ActionUiState.Error("Trend Radar timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("TREND_RADAR", config.primaryAiModel, e)
                _trendRadarState.value = ActionUiState.Error(e.localizedMessage ?: "Trend Radar failed.")
            }
        }
    }

    fun analyzeCompetitor(
        publicUrl: String,
        observations: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        if (publicUrl.isBlank()) {
            _competitorState.value = ActionUiState.Error("Submit a public content link to analyze.")
            return
        }
        val gateError = checkGate(
            profile, config, SubscriptionTier.ELITE, creditCost = 2L,
            featureFlagEnabled = config.competitorIntelEnabled, featureLabel = "Competitor Intelligence"
        )
        if (gateError != null) {
            _competitorState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _competitorState.value = ActionUiState.Loading
            try {
                val linkMeta = PublicTrendsAndLinkHelper.fetchPublicLinkMetadata(publicUrl)
                val metaText = if (linkMeta.isPublicMetadataFetched) {
                    "Platform: ${linkMeta.platform}\nTitle: ${linkMeta.title}\nAuthor: ${linkMeta.author}\nDescription: ${linkMeta.description}"
                } else {
                    linkMeta.statusNotice
                }
                val aiRes = aiService.analyzeCompetitorLink(
                    publicUrl = publicUrl.trim(),
                    fetchedMetadataSummary = metaText,
                    creatorObservations = observations,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                val output = CompetitorOutput(linkMeta, aiRes.data)
                _competitorState.value = ActionUiState.Success(output)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "COMPETITOR_INTEL",
                        title = "Competitor: ${linkMeta.title.ifBlank { linkMeta.platform }}".take(100),
                        summary = aiRes.data.detectedTheme.take(200),
                        contentBody = buildString {
                            appendLine("URL: $publicUrl")
                            appendLine("Theme: ${aiRes.data.detectedTheme}")
                            appendLine("Structure: ${aiRes.data.videoStructureBreakdown}")
                            appendLine("Competing Angles:\n- ${aiRes.data.originalCompetingAngles.joinToString("\n- ")}")
                        },
                        platform = linkMeta.platform,
                        score = 85L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 2L,
                    feature = "COMPETITOR_INTEL",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _competitorState.value = ActionUiState.Error("Competitor analysis timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("COMPETITOR_INTEL", config.primaryAiModel, e)
                _competitorState.value = ActionUiState.Error(e.localizedMessage ?: "Competitor analysis failed.")
            }
        }
    }

    fun generateCaptionsAndHashtags(
        platform: String,
        videoSummary: String,
        ctaGoal: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        if (videoSummary.isBlank()) {
            _captionState.value = ActionUiState.Error("Describe your video to generate captions and hashtags.")
            return
        }
        val gateError = checkGate(profile, config, SubscriptionTier.PRO, creditCost = 1L, featureLabel = "Caption & Hashtag Generator")
        if (gateError != null) {
            _captionState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _captionState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.generateCaptionsAndHashtags(
                    platform = platform,
                    videoSummary = videoSummary.trim(),
                    ctaGoal = ctaGoal,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                _captionState.value = ActionUiState.Success(aiRes.data)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "CAPTION_SET",
                        title = "$platform Captions: ${videoSummary.take(65)}",
                        summary = aiRes.data.primaryCaption.take(150),
                        contentBody = "${aiRes.data.primaryCaption}\n\nAlt: ${aiRes.data.alternativeCaption}\n\nHashtags: ${(aiRes.data.broadHashtags + aiRes.data.nicheHashtags).joinToString(" ")}",
                        platform = platform,
                        score = 87L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 1L,
                    feature = "CAPTION_GENERATOR",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _captionState.value = ActionUiState.Error("Caption generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("CAPTION_GENERATOR", config.primaryAiModel, e)
                _captionState.value = ActionUiState.Error(e.localizedMessage ?: "Failed to generate captions.")
            }
        }
    }

    fun loadVideoForCoverPicker(context: Context, uri: Uri) {
        viewModelScope.launch {
            _coverPickerState.value = ActionUiState.Loading
            _coverSaveNotice.value = null
            val res = VideoProcessingHelper.extractVideoFrames(context, uri, frameCount = 6, maxDimensionPx = 640)
            if (res.isSuccess) {
                _coverVideo.value = res.getOrNull()
                _coverPickerState.value = ActionUiState.Idle
            } else {
                _coverPickerState.value = ActionUiState.Error(
                    res.exceptionOrNull()?.localizedMessage ?: "Unable to extract video frames."
                )
            }
        }
    }

    fun evaluateCoverFrames(
        videoTopic: String,
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        val video = _coverVideo.value
        if (video == null) {
            _coverPickerState.value = ActionUiState.Error("Upload a video first to extract frames.")
            return
        }
        val gateError = checkGate(
            profile, config, SubscriptionTier.ELITE, creditCost = 2L,
            featureFlagEnabled = config.coverPickerEnabled, featureLabel = "AI Cover Picker"
        )
        if (gateError != null) {
            _coverPickerState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _coverPickerState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.evaluateCoverFrames(
                    frames = video.frames,
                    timestampsSec = video.frameTimestampsSec,
                    videoTopic = videoTopic,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                _coverPickerState.value = ActionUiState.Success(aiRes.data)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "COVER_PICK",
                        title = "Cover Pick: ${video.displayName.take(80)}",
                        summary = "Recommended Frame #${aiRes.data.recommendedFrameIndex + 1}",
                        contentBody = aiRes.data.summaryRecommendation,
                        platform = "Short-Form",
                        score = aiRes.data.evaluations.maxOfOrNull { it.overallScore }?.toLong() ?: 85L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 2L,
                    feature = "COVER_PICKER",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _coverPickerState.value = ActionUiState.Error("Cover evaluation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("COVER_PICKER", config.primaryAiModel, e)
                _coverPickerState.value = ActionUiState.Error(e.localizedMessage ?: "Cover evaluation failed.")
            }
        }
    }

    fun saveSelectedCover(context: Context, bitmap: Bitmap, label: String) {
        viewModelScope.launch {
            val res = VideoProcessingHelper.saveCoverBitmapToGallery(context, bitmap, label)
            _coverSaveNotice.value = if (res.isSuccess) {
                "Cover saved to ${res.getOrNull()}"
            } else {
                "Save failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun loadComparisonVideo(context: Context, isSlotA: Boolean, uri: Uri) {
        viewModelScope.launch {
            _comparisonState.value = ActionUiState.Loading
            val res = VideoProcessingHelper.extractVideoFrames(context, uri, frameCount = 3, maxDimensionPx = 560)
            if (res.isSuccess) {
                if (isSlotA) _compareVideoA.value = res.getOrNull() else _compareVideoB.value = res.getOrNull()
                _comparisonState.value = ActionUiState.Idle
            } else {
                _comparisonState.value = ActionUiState.Error(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to read video."
                )
            }
        }
    }

    fun runVideoComparison(
        profile: UserProfile,
        config: StudioConfig,
        brandVoice: BrandVoiceProfile
    ) {
        val vidA = _compareVideoA.value
        val vidB = _compareVideoB.value
        if (vidA == null || vidB == null) {
            _comparisonState.value = ActionUiState.Error("Select both Video A and Video B to compare.")
            return
        }
        val gateError = checkGate(
            profile, config, SubscriptionTier.ELITE, creditCost = 3L,
            featureFlagEnabled = config.videoComparisonEnabled, featureLabel = "Video Comparison"
        )
        if (gateError != null) {
            _comparisonState.value = ActionUiState.Error(gateError)
            return
        }

        viewModelScope.launch {
            _comparisonState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.compareTwoVideos(
                    framesA = vidA.frames,
                    framesB = vidB.frames,
                    labelA = vidA.displayName,
                    labelB = vidB.displayName,
                    brandVoice = brandVoice,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                val comp = aiRes.data
                _comparisonState.value = ActionUiState.Success(comp)
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "COMPARISON",
                        title = "A/B: ${vidA.displayName.take(40)} vs ${vidB.displayName.take(40)}",
                        summary = "Winner: ${comp.winnerLabel} (${comp.videoAScore} vs ${comp.videoBScore})",
                        contentBody = buildString {
                            appendLine("Winner: ${comp.winnerLabel}")
                            appendLine("Hooks: ${comp.hooksComparison}")
                            appendLine("Pacing: ${comp.pacingComparison}")
                            appendLine("Storytelling: ${comp.storytellingComparison}")
                            appendLine("Visual: ${comp.visualComparison}")
                            appendLine("CTAs: ${comp.ctaComparison}")
                            appendLine("Top Improvements:\n- ${comp.topImprovements.joinToString("\n- ")}")
                        },
                        platform = "A/B Test",
                        score = maxOf(comp.videoAScore, comp.videoBScore).toLong()
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 3L,
                    feature = "VIDEO_COMPARISON",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
            } catch (e: TimeoutCancellationException) {
                _comparisonState.value = ActionUiState.Error("Comparison timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logAiFailure("VIDEO_COMPARISON", config.primaryAiModel, e)
                _comparisonState.value = ActionUiState.Error(e.localizedMessage ?: "Comparison failed.")
            }
        }
    }
}
