package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SubscriptionTier(val label: String, val badge: String) {
    FREE("Free Creator", "FREE"),
    PRO("Warrior Creator Pro", "PRO"),
    ELITE("Warrior Creator Elite", "ELITE");

    companion object {
        fun fromRaw(raw: String): SubscriptionTier =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE
    }
}

enum class HistoryType(val label: String) {
    VIDEO_ANALYSIS("Video Analysis"),
    HOOK_SET("20 Hooks"),
    HOOK_SURGERY("Hook Surgery"),
    SCRIPT("Video Script"),
    CAPTION_SET("Captions & Tags"),
    CALENDAR_ITEM("Calendar"),
    COMPARISON("Comparison"),
    COMPETITOR_INTEL("Competitor Intel"),
    COVER_PICK("Cover Pick");

    companion object {
        fun fromRaw(raw: String): HistoryType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VIDEO_ANALYSIS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val email: String = "",
    val role: String = "CREATOR",
    val subscriptionTier: String = "FREE",
    val accountStatus: String = "ACTIVE",
    val aiCreditsRemaining: Long = 25L,
    val aiCreditsUsed: Long = 0L,
    val totalAnalyses: Long = 0L,
    val averageScore: Long = 0L,
    val streakDays: Long = 1L,
    val weeklyScores: List<Long> = emptyList(),
    val privacyShareAnalytics: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tier: SubscriptionTier
        get() = SubscriptionTier.fromRaw(subscriptionTier)

    val isAdminRole: Boolean
        get() = role == "ADMIN" || email.equals("godsredeemedwarrior@gmail.com", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class BrandVoiceProfile(
    @DocumentId val id: String = "",
    val brandName: String = "",
    val businessDescription: String = "",
    val niche: String = "",
    val targetAudience: String = "",
    val brandColors: String = "Hot Pink, Deep Magenta, Champagne Gold, Black, Warm Ivory",
    val toneOfVoice: String = "",
    val signaturePhrases: String = "",
    val productsServices: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toPromptContext(): String {
        if (brandName.isBlank() && niche.isBlank() && toneOfVoice.isBlank()) {
            return "Brand Voice: Not configured yet. Use an empowering, high-converting creator studio voice."
        }
        return buildString {
            appendLine("=== SAVED BRAND VOICE IDENTITY ===")
            if (brandName.isNotBlank()) appendLine("Brand Name: $brandName")
            if (businessDescription.isNotBlank()) appendLine("Business Description: $businessDescription")
            if (niche.isNotBlank()) appendLine("Niche: $niche")
            if (targetAudience.isNotBlank()) appendLine("Target Audience: $targetAudience")
            if (brandColors.isNotBlank()) appendLine("Brand Colors: $brandColors")
            if (toneOfVoice.isNotBlank()) appendLine("Tone of Voice: $toneOfVoice")
            if (signaturePhrases.isNotBlank()) appendLine("Signature Phrases: $signaturePhrases")
            if (productsServices.isNotBlank()) appendLine("Products/Services: $productsServices")
            appendLine("Ensure all generated ideas, hooks, dialogue, CTAs, and strategy reflect this exact brand identity.")
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CreatorHistoryItem(
    @DocumentId val id: String = "",
    val type: String = "VIDEO_ANALYSIS",
    val title: String = "",
    val summary: String = "",
    val contentBody: String = "",
    val platform: String = "TikTok",
    val score: Long = 0L,
    val favorite: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val historyType: HistoryType
        get() = HistoryType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class ContentCalendarEntry(
    @DocumentId val id: String = "",
    val dayLabel: String = "",
    val scheduledDate: String = "",
    val topic: String = "",
    val hook: String = "",
    val script: String = "",
    val caption: String = "",
    val hashtags: String = "",
    val platform: String = "TikTok",
    val completed: Boolean = false,
    val reminderEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachMessage(
    @DocumentId val id: String = "",
    val sender: String = "COACH",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioConfig(
    @DocumentId val id: String = "studio",
    val freePriceUsd: Double = 0.0,
    val proPriceUsd: Double = 29.0,
    val elitePriceUsd: Double = 79.0,
    val freeMonthlyCredits: Long = 25L,
    val proMonthlyCredits: Long = 250L,
    val eliteMonthlyCredits: Long = 1000L,
    val primaryAiModel: String = "gemini-4-hydrogen",
    val fallbackAiModel: String = "gemini-3.5-flash-lite",
    val trendRadarEnabled: Boolean = true,
    val competitorIntelEnabled: Boolean = true,
    val coverPickerEnabled: Boolean = true,
    val videoComparisonEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val subject: String = "",
    val message: String = "",
    val status: String = "OPEN",
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TelemetryLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feature: String = "",
    val modelUsed: String = "",
    val estimatedTokens: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
    val status: String = "SUCCESS",
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Structured AI Result Models ---

data class TimestampEditTip(
    val timestamp: String,
    val action: String,
    val reason: String
)

data class ViralityAnalysisResult(
    val overallViralScore: Int,
    val hookScore: Int,
    val engagementScore: Int,
    val contentQualityScore: Int,
    val openingThreeSecondHook: String,
    val pacingAndEditing: String,
    val storytellingQuality: String,
    val audienceEngagementPotential: String,
    val visualQuality: String,
    val audioAndMessaging: String,
    val ctaEffectiveness: String,
    val retentionAnalysis: String,
    val suggestedImprovements: List<String>,
    val timestampedEdits: List<TimestampEditTip>,
    val conservativeScenario: String,
    val baselineScenario: String,
    val breakoutScenario: String,
    val uncertaintyDisclaimer: String
)

data class GeneratedHookItem(
    val category: String,
    val hookText: String,
    val angleTip: String
)

data class HookRewriteItem(
    val versionLabel: String,
    val rewrittenHook: String,
    val whyItWorks: String
)

data class ScriptScene(
    val timeRange: String,
    val sceneDirection: String,
    val spokenDialogue: String,
    val onScreenCaption: String,
    val transitionNote: String
)

data class VideoScriptResult(
    val title: String,
    val durationLabel: String,
    val openingHook: String,
    val scenes: List<ScriptScene>,
    val closingCta: String,
    val captionAndHashtags: String
)

data class TrendRadarItem(
    val topic: String,
    val formatIdea: String,
    val hashtags: List<String>,
    val relevanceScore: Int,
    val whyTrending: String,
    val hookStarter: String
)

data class CompetitorAnalysisResult(
    val detectedTheme: String,
    val openingHooksUsed: List<String>,
    val videoStructureBreakdown: String,
    val postingPatternNotes: String,
    val engagementSignalsNote: String,
    val originalCompetingAngles: List<String>
)

data class CaptionAndHashtagResult(
    val platform: String,
    val primaryCaption: String,
    val alternativeCaption: String,
    val broadHashtags: List<String>,
    val nicheHashtags: List<String>,
    val ctaLine: String
)

data class CoverFrameEvaluation(
    val frameIndex: Int,
    val overallScore: Int,
    val facialExpressionScore: Int,
    val compositionScore: Int,
    val readabilityScore: Int,
    val visualClarityScore: Int,
    val curiosityScore: Int,
    val overlayTextSuggestion: String,
    val rationale: String
)

data class CoverPickerResult(
    val recommendedFrameIndex: Int,
    val summaryRecommendation: String,
    val evaluations: List<CoverFrameEvaluation>
)

data class VideoComparisonResult(
    val winnerLabel: String,
    val videoAScore: Int,
    val videoBScore: Int,
    val hooksComparison: String,
    val pacingComparison: String,
    val storytellingComparison: String,
    val visualComparison: String,
    val ctaComparison: String,
    val engagementComparison: String,
    val videoAStrengths: List<String>,
    val videoAWeaknesses: List<String>,
    val videoBStrengths: List<String>,
    val videoBWeaknesses: List<String>,
    val topImprovements: List<String>
)
