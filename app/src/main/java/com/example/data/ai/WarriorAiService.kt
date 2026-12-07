package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CaptionAndHashtagResult
import com.example.data.model.CoachMessage
import com.example.data.model.CompetitorAnalysisResult
import com.example.data.model.ContentCalendarEntry
import com.example.data.model.CoverFrameEvaluation
import com.example.data.model.CoverPickerResult
import com.example.data.model.GeneratedHookItem
import com.example.data.model.HookRewriteItem
import com.example.data.model.ScriptScene
import com.example.data.model.TimestampEditTip
import com.example.data.model.TrendRadarItem
import com.example.data.model.VideoComparisonResult
import com.example.data.model.VideoScriptResult
import com.example.data.model.ViralityAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "WarriorAiService"
private const val PRIMARY_MODEL_DEFAULT = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_DEFAULT = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiExecutionResult<T>(
    val data: T,
    val modelUsed: String,
    val estimatedTokens: Long
)

class WarriorAiService {

    private fun thinkingLevelForModel(modelName: String): ThinkingLevel =
        if (modelName.contains("flash-lite", ignoreCase = true)) {
            ThinkingLevel.MINIMAL
        } else {
            // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400; use LOW.
            ThinkingLevel.LOW
        }

    private fun createStructuredModel(
        modelName: String,
        schema: Schema,
        maxTokens: Int = 4096,
        systemPrompt: String? = null
    ): GenerativeModel {
        val level = thinkingLevelForModel(modelName)
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt?.let { content { text(it) } }
        )
    }

    private fun createChatModel(modelName: String, systemPrompt: String): GenerativeModel {
        val level = thinkingLevelForModel(modelName)
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryName: String,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient failure; falling back to $fallbackName", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
    }

    private suspend fun streamStructuredJson(
        schema: Schema,
        promptContent: Content,
        maxTokens: Int = 4096,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT,
        systemPrompt: String? = null
    ): Pair<JSONObject, String> {
        val pName = primaryModelName.ifBlank { PRIMARY_MODEL_DEFAULT }
        val fName = fallbackModelName.ifBlank { FALLBACK_MODEL_DEFAULT }
        val primary by lazy { createStructuredModel(pName, schema, maxTokens, systemPrompt) }
        val fallback by lazy { createStructuredModel(fName, schema, maxTokens, systemPrompt) }

        return runWithFallback(primary, fallback, pName, fName) { model, usedName ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val raw = buffer.toString()
            if (raw.isBlank()) {
                throw IllegalStateException("AI model returned an empty response.")
            }
            JSONObject(raw) to usedName
        }
    }

    // 1. AI Video Virality Analyzer (supports uploaded frames OR public link)
    suspend fun analyzeVideoVirality(
        frames: List<Bitmap>,
        frameTimestampsSec: List<Double>,
        videoTitleOrUrl: String,
        videoTechnicalSummary: String,
        platform: String,
        creatorNotes: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<ViralityAnalysisResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "overallViralScore" to Schema.integer(description = "0 to 100 overall viral potential score"),
                "hookScore" to Schema.integer(description = "0 to 100 opening 3-second hook score"),
                "engagementScore" to Schema.integer(description = "0 to 100 audience engagement potential score"),
                "contentQualityScore" to Schema.integer(description = "0 to 100 production and storytelling quality score"),
                "openingThreeSecondHook" to Schema.string(description = "Detailed evaluation of the first 3 seconds"),
                "pacingAndEditing" to Schema.string(description = "Evaluation of cuts, pacing, and visual rhythm"),
                "storytellingQuality" to Schema.string(description = "Narrative arc, tension, and payoff critique"),
                "audienceEngagementPotential" to Schema.string(description = "Comment, share, save, and rewatch triggers"),
                "visualQuality" to Schema.string(description = "Lighting, framing, text placement, and visual clarity"),
                "audioAndMessaging" to Schema.string(description = "Clarity of message, spoken delivery, and sound cues"),
                "ctaEffectiveness" to Schema.string(description = "Effectiveness of the call-to-action"),
                "retentionAnalysis" to Schema.string(description = "Where viewers likely drop off and how to hold retention"),
                "suggestedImprovements" to Schema.array(items = Schema.string(), description = "5 concrete improvements"),
                "timestampedEdits" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timestamp" to Schema.string(description = "e.g. 0:00-0:03"),
                            "action" to Schema.string(description = "Specific edit recommendation"),
                            "reason" to Schema.string(description = "Why this edit helps retention")
                        )
                    )
                ),
                "conservativeScenario" to Schema.string(description = "Conservative directional reach scenario without guarantees"),
                "baselineScenario" to Schema.string(description = "Baseline directional reach scenario without guarantees"),
                "breakoutScenario" to Schema.string(description = "Optimistic breakout scenario without guarantees"),
                "uncertaintyDisclaimer" to Schema.string(description = "Clear disclaimer stating estimates are not guaranteed")
            )
        )

        val prompt = content {
            frames.forEachIndexed { idx, bmp ->
                val sec = frameTimestampsSec.getOrNull(idx) ?: idx.toDouble()
                text("Video Keyframe #${idx + 1} at ${String.format("%.1f", sec)}s:")
                image(bmp)
            }
            text(
                """
                Analyze this short-form video for $platform under Redeemed Warrior Viral Studio AI.
                ${brandVoice.toPromptContext()}
                Source / Title / Link: $videoTitleOrUrl
                Technical Video Metadata: $videoTechnicalSummary
                Creator Context / Notes: ${creatorNotes.ifBlank { "None provided" }}
                
                Evaluate strictly and honestly:
                - Opening 3-second hook, pacing & editing, storytelling, engagement potential, visual quality, audio/messaging, CTA effectiveness, and retention opportunities.
                - Provide scores from 0 to 100.
                - Provide timestamped editing recommendations and actionable improvements.
                - For estimated performance scenarios (conservative, baseline, breakout), describe realistic qualitative/directional engagement outcomes and NEVER guarantee exact views or viral success. Always include a clear uncertainty disclaimer.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 6144,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val improvementsArr = json.optJSONArray("suggestedImprovements")
        val improvements = (0 until (improvementsArr?.length() ?: 0)).map { improvementsArr!!.getString(it) }

        val editsArr = json.optJSONArray("timestampedEdits")
        val edits = (0 until (editsArr?.length() ?: 0)).map { i ->
            val obj = editsArr!!.getJSONObject(i)
            TimestampEditTip(
                timestamp = obj.optString("timestamp", "0:00"),
                action = obj.optString("action", ""),
                reason = obj.optString("reason", "")
            )
        }

        val result = ViralityAnalysisResult(
            overallViralScore = json.optInt("overallViralScore", 0).coerceIn(0, 100),
            hookScore = json.optInt("hookScore", 0).coerceIn(0, 100),
            engagementScore = json.optInt("engagementScore", 0).coerceIn(0, 100),
            contentQualityScore = json.optInt("contentQualityScore", 0).coerceIn(0, 100),
            openingThreeSecondHook = json.optString("openingThreeSecondHook"),
            pacingAndEditing = json.optString("pacingAndEditing"),
            storytellingQuality = json.optString("storytellingQuality"),
            audienceEngagementPotential = json.optString("audienceEngagementPotential"),
            visualQuality = json.optString("visualQuality"),
            audioAndMessaging = json.optString("audioAndMessaging"),
            ctaEffectiveness = json.optString("ctaEffectiveness"),
            retentionAnalysis = json.optString("retentionAnalysis"),
            suggestedImprovements = improvements,
            timestampedEdits = edits,
            conservativeScenario = json.optString("conservativeScenario"),
            baselineScenario = json.optString("baselineScenario"),
            breakoutScenario = json.optString("breakoutScenario"),
            uncertaintyDisclaimer = json.optString(
                "uncertaintyDisclaimer",
                "Estimated performance scenarios are directional AI projections based on content signals only and are never guaranteed."
            )
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 600L)
    }

    // 2. AI Hook Generator (20 hooks across 8 categories)
    suspend fun generate20Hooks(
        nicheOrTopic: String,
        focusCategory: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<List<GeneratedHookItem>> {
        val schema = Schema.obj(
            properties = mapOf(
                "hooks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "category" to Schema.string(description = "One of: Curiosity, Storytelling, Emotional, Controversial-but-Respectful, Educational, Funny, Sales, Personal Experience"),
                            "hookText" to Schema.string(description = "Scroll-stopping opening line under 18 words"),
                            "angleTip" to Schema.string(description = "Short delivery or visual tip")
                        )
                    ),
                    description = "Exactly 20 powerful hooks"
                )
            )
        )

        val prompt = content {
            text(
                """
                Generate exactly 20 high-converting short-form video hooks for: "$nicheOrTopic".
                Category Emphasis: $focusCategory (still cover all 8 categories: Curiosity, Storytelling, Emotional, Controversial-but-Respectful, Educational, Funny, Sales, Personal Experience across the 20 hooks).
                ${brandVoice.toPromptContext()}
                Make every hook punchy, authentic, and tailored to short-form video (TikTok, Reels, Shorts).
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 8192,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("hooks")
        val hooks = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            GeneratedHookItem(
                category = obj.optString("category", "Curiosity"),
                hookText = obj.optString("hookText", ""),
                angleTip = obj.optString("angleTip", "")
            )
        }
        return AiExecutionResult(hooks, usedModel, json.toString().length.toLong() / 4L + 300L)
    }

    // 3. Hook Surgery (5 stronger rewrites + attention psychology explanation)
    suspend fun performHookSurgery(
        originalHook: String,
        targetPlatform: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<List<HookRewriteItem>> {
        val schema = Schema.obj(
            properties = mapOf(
                "rewrites" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "versionLabel" to Schema.string(description = "Hook angle label e.g. Pattern Interrupt, High-Stakes Story"),
                            "rewrittenHook" to Schema.string(description = "Stronger rewritten opening line"),
                            "whyItWorks" to Schema.string(description = "Explanation of why this version captures attention")
                        )
                    ),
                    description = "Exactly 5 stronger rewritten alternatives"
                )
            )
        )

        val prompt = content {
            text(
                """
                Perform Hook Surgery on this opening line for $targetPlatform:
                Original Hook: "$originalHook"
                ${brandVoice.toPromptContext()}
                Rewrite it into 5 distinctly stronger alternatives and explain why each version captures viewer attention in the first 3 seconds.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 4096,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("rewrites")
        val items = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            HookRewriteItem(
                versionLabel = obj.optString("versionLabel", "Alternative ${i + 1}"),
                rewrittenHook = obj.optString("rewrittenHook", ""),
                whyItWorks = obj.optString("whyItWorks", "")
            )
        }
        return AiExecutionResult(items, usedModel, json.toString().length.toLong() / 4L + 250L)
    }

    // 4. AI Script Writer (15s, 30s, 60s, 90s)
    suspend fun generateScript(
        topic: String,
        durationSeconds: Int,
        platform: String,
        goal: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<VideoScriptResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(),
                "durationLabel" to Schema.string(),
                "openingHook" to Schema.string(),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timeRange" to Schema.string(),
                            "sceneDirection" to Schema.string(),
                            "spokenDialogue" to Schema.string(),
                            "onScreenCaption" to Schema.string(),
                            "transitionNote" to Schema.string()
                        )
                    )
                ),
                "closingCta" to Schema.string(),
                "captionAndHashtags" to Schema.string()
            )
        )

        val prompt = content {
            text(
                """
                Write a complete, production-ready ${durationSeconds}-second short-form video script for $platform.
                Topic: $topic
                Primary Goal: $goal
                ${brandVoice.toPromptContext()}
                Include a scroll-stopping opening hook, beat-by-beat scene directions, natural spoken dialogue timed to $durationSeconds seconds, on-screen text captions, visual transitions, and a clear CTA.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 6144,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("scenes")
        val scenes = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            ScriptScene(
                timeRange = obj.optString("timeRange"),
                sceneDirection = obj.optString("sceneDirection"),
                spokenDialogue = obj.optString("spokenDialogue"),
                onScreenCaption = obj.optString("onScreenCaption"),
                transitionNote = obj.optString("transitionNote")
            )
        }

        val result = VideoScriptResult(
            title = json.optString("title", topic),
            durationLabel = json.optString("durationLabel", "${durationSeconds}s"),
            openingHook = json.optString("openingHook"),
            scenes = scenes,
            closingCta = json.optString("closingCta"),
            captionAndHashtags = json.optString("captionAndHashtags")
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 400L)
    }

    // 5. Trend Radar Discovery
    suspend fun generateTrendRadar(
        platform: String,
        timeframe: String,
        region: String,
        niche: String,
        liveSignalsContext: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<List<TrendRadarItem>> {
        val schema = Schema.obj(
            properties = mapOf(
                "trends" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "topic" to Schema.string(),
                            "formatIdea" to Schema.string(),
                            "hashtags" to Schema.array(items = Schema.string()),
                            "relevanceScore" to Schema.integer(),
                            "whyTrending" to Schema.string(),
                            "hookStarter" to Schema.string()
                        )
                    )
                )
            )
        )

        val prompt = content {
            text(
                """
                Act as the Trend Radar engine for $platform ($timeframe trends, Region: $region).
                Creator Niche Focus: ${niche.ifBlank { brandVoice.niche.ifBlank { "Creator Growth & Lifestyle" } }}
                ${brandVoice.toPromptContext()}
                Live External Signals Available:
                $liveSignalsContext
                
                Synthesize 8 actionable trending topics, content formats, relevant hashtags, relevance scores (0-100), and ready-to-film hook starters. Be transparent and avoid fabricating fake exact view counts.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 6144,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("trends")
        val trends = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            val tagsArr = obj.optJSONArray("hashtags")
            val tags = (0 until (tagsArr?.length() ?: 0)).map { tagsArr!!.getString(it) }
            TrendRadarItem(
                topic = obj.optString("topic"),
                formatIdea = obj.optString("formatIdea"),
                hashtags = tags,
                relevanceScore = obj.optInt("relevanceScore", 75).coerceIn(0, 100),
                whyTrending = obj.optString("whyTrending"),
                hookStarter = obj.optString("hookStarter")
            )
        }
        return AiExecutionResult(trends, usedModel, json.toString().length.toLong() / 4L + 350L)
    }

    // 6. Competitor Intelligence
    suspend fun analyzeCompetitorLink(
        publicUrl: String,
        fetchedMetadataSummary: String,
        creatorObservations: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<CompetitorAnalysisResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "detectedTheme" to Schema.string(),
                "openingHooksUsed" to Schema.array(items = Schema.string()),
                "videoStructureBreakdown" to Schema.string(),
                "postingPatternNotes" to Schema.string(),
                "engagementSignalsNote" to Schema.string(),
                "originalCompetingAngles" to Schema.array(items = Schema.string())
            )
        )

        val prompt = content {
            text(
                """
                Perform ethical Competitor Intelligence on this public content submission:
                URL: $publicUrl
                Publicly Retrieved Metadata: $fetchedMetadataSummary
                User-Submitted Public Context / Transcript / Notes: ${creatorObservations.ifBlank { "None provided" }}
                ${brandVoice.toPromptContext()}
                
                Strictly analyze only available public details without fabricating private metrics or bypassing restrictions.
                Identify likely opening hooks, video structure, content themes, posting cadence insights, engagement signals (or note when unavailable), and 5 original competing content angles tailored to the user's Brand Voice.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 4096,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val hooksArr = json.optJSONArray("openingHooksUsed")
        val hooks = (0 until (hooksArr?.length() ?: 0)).map { hooksArr!!.getString(it) }
        val anglesArr = json.optJSONArray("originalCompetingAngles")
        val angles = (0 until (anglesArr?.length() ?: 0)).map { anglesArr!!.getString(it) }

        val result = CompetitorAnalysisResult(
            detectedTheme = json.optString("detectedTheme"),
            openingHooksUsed = hooks,
            videoStructureBreakdown = json.optString("videoStructureBreakdown"),
            postingPatternNotes = json.optString("postingPatternNotes"),
            engagementSignalsNote = json.optString("engagementSignalsNote"),
            originalCompetingAngles = angles
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 300L)
    }

    // 7. AI Content Calendar (7-day or 30-day)
    suspend fun generateContentCalendar(
        daysCount: Int,
        goal: String,
        primaryPlatform: String,
        startDateLabel: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<List<ContentCalendarEntry>> {
        val schema = Schema.obj(
            properties = mapOf(
                "entries" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dayLabel" to Schema.string(description = "e.g. Day 1"),
                            "scheduledDate" to Schema.string(description = "YYYY-MM-DD or Day label"),
                            "topic" to Schema.string(),
                            "hook" to Schema.string(),
                            "script" to Schema.string(),
                            "caption" to Schema.string(),
                            "hashtags" to Schema.string(),
                            "platform" to Schema.string()
                        )
                    )
                )
            )
        )

        val clampedDays = if (daysCount >= 30) 30 else 7
        val prompt = content {
            text(
                """
                Create a personalized $clampedDays-day short-form content calendar starting $startDateLabel.
                Primary Platform Focus: $primaryPlatform (mix in cross-posting recommendations when helpful).
                Creator Goal: $goal
                ${brandVoice.toPromptContext()}
                
                Generate $clampedDays entries with Day 1..Day $clampedDays, topic, scroll-stopping hook, concise filming script, caption, hashtags, and recommended platform.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 8192,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("entries")
        val list = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            ContentCalendarEntry(
                dayLabel = obj.optString("dayLabel", "Day ${i + 1}").take(40),
                scheduledDate = obj.optString("scheduledDate", startDateLabel).take(30),
                topic = obj.optString("topic", "Creator Content").take(200),
                hook = obj.optString("hook", "").take(400),
                script = obj.optString("script", "").take(6000),
                caption = obj.optString("caption", "").take(2200),
                hashtags = obj.optString("hashtags", "").take(600),
                platform = obj.optString("platform", primaryPlatform).take(40),
                completed = false,
                reminderEnabled = false
            )
        }
        return AiExecutionResult(list, usedModel, json.toString().length.toLong() / 4L + 500L)
    }

    // 8. AI Caption & Hashtag Generator
    suspend fun generateCaptionsAndHashtags(
        platform: String,
        videoSummary: String,
        ctaGoal: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<CaptionAndHashtagResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "platform" to Schema.string(),
                "primaryCaption" to Schema.string(),
                "alternativeCaption" to Schema.string(),
                "broadHashtags" to Schema.array(items = Schema.string()),
                "nicheHashtags" to Schema.array(items = Schema.string()),
                "ctaLine" to Schema.string()
            )
        )

        val prompt = content {
            text(
                """
                Generate platform-optimized captions and hashtags specifically formatted for $platform.
                Video Topic / Summary: $videoSummary
                Desired CTA: $ctaGoal
                ${brandVoice.toPromptContext()}
                Include a primary high-converting caption, an alternative short punchy caption, broad discovery hashtags, targeted niche hashtags, and a strong CTA line.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 4096,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val broadArr = json.optJSONArray("broadHashtags")
        val nicheArr = json.optJSONArray("nicheHashtags")
        val result = CaptionAndHashtagResult(
            platform = json.optString("platform", platform),
            primaryCaption = json.optString("primaryCaption"),
            alternativeCaption = json.optString("alternativeCaption"),
            broadHashtags = (0 until (broadArr?.length() ?: 0)).map { broadArr!!.getString(it) },
            nicheHashtags = (0 until (nicheArr?.length() ?: 0)).map { nicheArr!!.getString(it) },
            ctaLine = json.optString("ctaLine")
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 220L)
    }

    // 9. AI Cover Picker (Multimodal scoring of extracted video frames)
    suspend fun evaluateCoverFrames(
        frames: List<Bitmap>,
        timestampsSec: List<Double>,
        videoTopic: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<CoverPickerResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "recommendedFrameIndex" to Schema.integer(description = "0-based index of the single best thumbnail frame"),
                "summaryRecommendation" to Schema.string(description = "Why the winning cover stands out"),
                "evaluations" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "frameIndex" to Schema.integer(),
                            "overallScore" to Schema.integer(),
                            "facialExpressionScore" to Schema.integer(),
                            "compositionScore" to Schema.integer(),
                            "readabilityScore" to Schema.integer(),
                            "visualClarityScore" to Schema.integer(),
                            "curiosityScore" to Schema.integer(),
                            "overlayTextSuggestion" to Schema.string(),
                            "rationale" to Schema.string()
                        )
                    )
                )
            )
        )

        val prompt = content {
            frames.forEachIndexed { idx, bmp ->
                val sec = timestampsSec.getOrNull(idx) ?: idx.toDouble()
                text("Candidate Frame Index $idx (${String.format("%.1f", sec)}s):")
                image(bmp)
            }
            text(
                """
                Evaluate each candidate frame (indices 0 to ${frames.size - 1}) as a high-CTR video cover thumbnail.
                Video Topic: ${videoTopic.ifBlank { "Short-form creator video" }}
                ${brandVoice.toPromptContext()}
                Score each frame 0-100 on facial expressions, composition, readability for cover text, visual clarity, and curiosity, and recommend an overlay text headline.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 4096,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        val arr = json.optJSONArray("evaluations")
        val evals = (0 until (arr?.length() ?: 0)).map { i ->
            val obj = arr!!.getJSONObject(i)
            CoverFrameEvaluation(
                frameIndex = obj.optInt("frameIndex", i).coerceIn(0, (frames.size - 1).coerceAtLeast(0)),
                overallScore = obj.optInt("overallScore", 70).coerceIn(0, 100),
                facialExpressionScore = obj.optInt("facialExpressionScore", 70).coerceIn(0, 100),
                compositionScore = obj.optInt("compositionScore", 70).coerceIn(0, 100),
                readabilityScore = obj.optInt("readabilityScore", 70).coerceIn(0, 100),
                visualClarityScore = obj.optInt("visualClarityScore", 70).coerceIn(0, 100),
                curiosityScore = obj.optInt("curiosityScore", 70).coerceIn(0, 100),
                overlayTextSuggestion = obj.optString("overlayTextSuggestion"),
                rationale = obj.optString("rationale")
            )
        }
        val recIdx = json.optInt("recommendedFrameIndex", 0).coerceIn(0, (frames.size - 1).coerceAtLeast(0))
        val result = CoverPickerResult(
            recommendedFrameIndex = recIdx,
            summaryRecommendation = json.optString("summaryRecommendation"),
            evaluations = evals
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 500L)
    }

    // 10. Video Comparison (Multimodal comparison of Video A vs Video B)
    suspend fun compareTwoVideos(
        framesA: List<Bitmap>,
        framesB: List<Bitmap>,
        labelA: String,
        labelB: String,
        brandVoice: BrandVoiceProfile,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT
    ): AiExecutionResult<VideoComparisonResult> {
        val schema = Schema.obj(
            properties = mapOf(
                "winnerLabel" to Schema.string(description = "Video A or Video B or Tie with brief summary"),
                "videoAScore" to Schema.integer(),
                "videoBScore" to Schema.integer(),
                "hooksComparison" to Schema.string(),
                "pacingComparison" to Schema.string(),
                "storytellingComparison" to Schema.string(),
                "visualComparison" to Schema.string(),
                "ctaComparison" to Schema.string(),
                "engagementComparison" to Schema.string(),
                "videoAStrengths" to Schema.array(items = Schema.string()),
                "videoAWeaknesses" to Schema.array(items = Schema.string()),
                "videoBStrengths" to Schema.array(items = Schema.string()),
                "videoBWeaknesses" to Schema.array(items = Schema.string()),
                "topImprovements" to Schema.array(items = Schema.string())
            )
        )

        val prompt = content {
            framesA.take(3).forEachIndexed { idx, bmp ->
                text("VIDEO A ($labelA) - Frame ${idx + 1}:")
                image(bmp)
            }
            framesB.take(3).forEachIndexed { idx, bmp ->
                text("VIDEO B ($labelB) - Frame ${idx + 1}:")
                image(bmp)
            }
            text(
                """
                Compare Video A ($labelA) and Video B ($labelB) across Hooks, Pacing, Storytelling, Visual Presentation, CTAs, and Engagement Potential.
                ${brandVoice.toPromptContext()}
                Identify strengths, weaknesses, and concrete suggested improvements for both videos.
                """.trimIndent()
            )
        }

        val (json, usedModel) = streamStructuredJson(
            schema = schema,
            promptContent = prompt,
            maxTokens = 6144,
            primaryModelName = primaryModelName,
            fallbackModelName = fallbackModelName
        )

        fun readList(key: String): List<String> {
            val a = json.optJSONArray(key)
            return (0 until (a?.length() ?: 0)).map { a!!.getString(it) }
        }

        val result = VideoComparisonResult(
            winnerLabel = json.optString("winnerLabel", "Video A"),
            videoAScore = json.optInt("videoAScore", 75).coerceIn(0, 100),
            videoBScore = json.optInt("videoBScore", 75).coerceIn(0, 100),
            hooksComparison = json.optString("hooksComparison"),
            pacingComparison = json.optString("pacingComparison"),
            storytellingComparison = json.optString("storytellingComparison"),
            visualComparison = json.optString("visualComparison"),
            ctaComparison = json.optString("ctaComparison"),
            engagementComparison = json.optString("engagementComparison"),
            videoAStrengths = readList("videoAStrengths"),
            videoAWeaknesses = readList("videoAWeaknesses"),
            videoBStrengths = readList("videoBStrengths"),
            videoBWeaknesses = readList("videoBWeaknesses"),
            topImprovements = readList("topImprovements")
        )
        return AiExecutionResult(result, usedModel, json.toString().length.toLong() / 4L + 600L)
    }

    // 11. AI Viral Coach (Multi-turn Streaming Chat)
    suspend fun streamCoachReply(
        userMessage: String,
        historyMessages: List<CoachMessage>,
        brandVoice: BrandVoiceProfile,
        creatorStatsSummary: String,
        primaryModelName: String = PRIMARY_MODEL_DEFAULT,
        fallbackModelName: String = FALLBACK_MODEL_DEFAULT,
        onPartialText: (String) -> Unit
    ): AiExecutionResult<String> {
        val systemPrompt = """
            You are the Redeemed Warrior AI Viral Coach — an elite, empowering short-form social media strategist.
            You help creators review video ideas, strengthen weak hooks, refine their niche, explain analytics honestly, design growth experiments, and ethically monetize their audiences.
            ${brandVoice.toPromptContext()}
            Creator Performance Snapshot: $creatorStatsSummary
            Never guarantee exact view counts. Be warm, tactical, direct, and structured with clear bullet points.
        """.trimIndent()

        val pName = primaryModelName.ifBlank { PRIMARY_MODEL_DEFAULT }
        val fName = fallbackModelName.ifBlank { FALLBACK_MODEL_DEFAULT }
        val primary by lazy { createChatModel(pName, systemPrompt) }
        val fallback by lazy { createChatModel(fName, systemPrompt) }

        val chatHistory = historyMessages.takeLast(16).map { msg ->
            val role = if (msg.sender == "USER") "user" else "model"
            content(role) { text(msg.message) }
        }

        val (reply, usedModel) = runWithFallback(primary, fallback, pName, fName) { model, usedName ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            val full = buffer.toString()
            if (full.isBlank()) {
                throw IllegalStateException("AI Coach returned an empty response.")
            }
            full to usedName
        }

        return AiExecutionResult(reply, usedModel, reply.length.toLong() / 4L + 300L)
    }
}
