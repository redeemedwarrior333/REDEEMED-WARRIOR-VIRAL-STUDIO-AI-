package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.WarriorAiService
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CoachMessage
import com.example.data.model.ContentCalendarEntry
import com.example.data.model.CreatorHistoryItem
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.data.repository.StudioRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ActionUiState<out T> {
    data object Idle : ActionUiState<Nothing>
    data object Loading : ActionUiState<Nothing>
    data class Streaming(val text: String) : ActionUiState<Nothing>
    data class Success<T>(val data: T) : ActionUiState<T>
    data class Error(val message: String) : ActionUiState<Nothing>
}

class StudioMainViewModel(
    private val repository: StudioRepository,
    private val aiService: WarriorAiService,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "StudioMainVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
        }
    }

    private fun <T> Flow<T>.toSafeStateFlow(tagLabel: String): StateFlow<DataUiState<T>> =
        this.map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", root)
                emit(DataUiState.Error(root.localizedMessage ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val userProfileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeStateFlow("userProfile")

    val brandVoiceState: StateFlow<DataUiState<BrandVoiceProfile?>> =
        repository.observeBrandVoice(currentUserId).toSafeStateFlow("brandVoice")

    val historyState: StateFlow<DataUiState<List<CreatorHistoryItem>>> =
        repository.observeHistory(currentUserId).toSafeStateFlow("history")

    val calendarState: StateFlow<DataUiState<List<ContentCalendarEntry>>> =
        repository.observeCalendar(currentUserId).toSafeStateFlow("calendar")

    val coachMessagesState: StateFlow<DataUiState<List<CoachMessage>>> =
        repository.observeCoachMessages(currentUserId).toSafeStateFlow("coachMessages")

    val studioConfigState: StateFlow<DataUiState<StudioConfig>> =
        repository.observeStudioConfig().toSafeStateFlow("studioConfig")

    val myTicketsState: StateFlow<DataUiState<List<SupportTicket>>> =
        repository.observeMyTickets(currentUserId).toSafeStateFlow("supportTickets")

    private val _coachStreamState = MutableStateFlow<ActionUiState<String>>(ActionUiState.Idle)
    val coachStreamState: StateFlow<ActionUiState<String>> = _coachStreamState.asStateFlow()

    private val _calendarGenState = MutableStateFlow<ActionUiState<String>>(ActionUiState.Idle)
    val calendarGenState: StateFlow<ActionUiState<String>> = _calendarGenState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun currentBrandVoice(): BrandVoiceProfile =
        (brandVoiceState.value as? DataUiState.Success)?.data ?: BrandVoiceProfile()

    fun currentUserProfile(): UserProfile =
        (userProfileState.value as? DataUiState.Success)?.data ?: UserProfile(userId = currentUserId)

    fun currentConfig(): StudioConfig =
        (studioConfigState.value as? DataUiState.Success)?.data ?: StudioConfig()

    fun saveBrandVoice(profile: BrandVoiceProfile) {
        viewModelScope.launch {
            val res = repository.saveBrandVoice(currentUserId, profile)
            _bannerMessage.value = if (res.isSuccess) {
                "Brand Voice saved and synced across all AI tools."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Unable to save Brand Voice."
            }
        }
    }

    fun toggleFavoriteHistory(item: CreatorHistoryItem) {
        viewModelScope.launch {
            repository.updateHistoryItem(
                userId = currentUserId,
                itemId = item.id,
                title = item.title,
                notes = item.notes,
                favorite = !item.favorite
            )
        }
    }

    fun updateHistoryItem(item: CreatorHistoryItem, newTitle: String, newNotes: String) {
        viewModelScope.launch {
            val res = repository.updateHistoryItem(
                userId = currentUserId,
                itemId = item.id,
                title = newTitle,
                notes = newNotes,
                favorite = item.favorite
            )
            _bannerMessage.value = if (res.isSuccess) "Saved changes." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteHistoryItem(itemId: String) {
        viewModelScope.launch {
            val res = repository.deleteHistoryItem(currentUserId, itemId)
            _bannerMessage.value = if (res.isSuccess) "Deleted item." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleCalendarEntry(entry: ContentCalendarEntry, completed: Boolean, reminderEnabled: Boolean) {
        viewModelScope.launch {
            repository.toggleCalendarEntry(currentUserId, entry.id, completed, reminderEnabled)
        }
    }

    fun generateContentCalendar(daysCount: Int, goal: String, primaryPlatform: String, startDate: String) {
        val profile = currentUserProfile()
        val config = currentConfig()
        if (config.maintenanceMode && !profile.isAdminRole) {
            _calendarGenState.value = ActionUiState.Error("Studio AI is temporarily in maintenance mode.")
            return
        }
        val requiredTier = if (daysCount >= 30) SubscriptionTier.PRO else SubscriptionTier.FREE
        if (profile.tier.ordinal < requiredTier.ordinal && !profile.isAdminRole) {
            _calendarGenState.value = ActionUiState.Error("30-Day Content Calendar requires Warrior Creator Pro or Elite.")
            return
        }
        val creditCost = if (daysCount >= 30) 4L else 2L
        if (profile.aiCreditsRemaining < creditCost && !profile.isAdminRole) {
            _calendarGenState.value = ActionUiState.Error("Insufficient AI credits ($creditCost required). Upgrade your plan or contact Admin.")
            return
        }

        viewModelScope.launch {
            _calendarGenState.value = ActionUiState.Loading
            try {
                val aiRes = aiService.generateContentCalendar(
                    daysCount = daysCount,
                    goal = goal,
                    primaryPlatform = primaryPlatform,
                    startDateLabel = startDate,
                    brandVoice = currentBrandVoice(),
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel
                )
                val saveRes = repository.replaceCalendarPlan(currentUserId, aiRes.data)
                if (saveRes.isFailure) {
                    throw saveRes.exceptionOrNull() ?: IllegalStateException("Failed to save calendar.")
                }
                repository.saveHistoryItem(
                    currentUserId,
                    CreatorHistoryItem(
                        type = "CALENDAR_ITEM",
                        title = "$daysCount-Day $primaryPlatform Plan",
                        summary = "${aiRes.data.size} scheduled posts generated for $goal",
                        contentBody = aiRes.data.joinToString("\n\n") {
                            "${it.dayLabel} (${it.platform}): ${it.topic}\nHook: ${it.hook}\nCaption: ${it.caption}\n${it.hashtags}"
                        },
                        platform = primaryPlatform,
                        score = 90L
                    )
                )
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = creditCost,
                    feature = "CONTENT_CALENDAR",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
                _calendarGenState.value = ActionUiState.Success("Generated ${aiRes.data.size}-day content plan.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Calendar generation timed out", e)
                _calendarGenState.value = ActionUiState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Calendar generation failed", e)
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 0L,
                    feature = "CONTENT_CALENDAR",
                    modelUsed = config.primaryAiModel,
                    estimatedTokens = 0L,
                    status = "ERROR",
                    errorMessage = e.localizedMessage ?: "Unknown error"
                )
                _calendarGenState.value = ActionUiState.Error(e.localizedMessage ?: "Failed to generate calendar.")
            }
        }
    }

    fun sendCoachMessage(userMessage: String) {
        if (userMessage.isBlank()) return
        val profile = currentUserProfile()
        val config = currentConfig()
        if (config.maintenanceMode && !profile.isAdminRole) {
            _coachStreamState.value = ActionUiState.Error("Studio AI is temporarily in maintenance mode.")
            return
        }
        if (profile.tier == SubscriptionTier.FREE && !profile.isAdminRole) {
            _coachStreamState.value = ActionUiState.Error("AI Viral Coach requires Warrior Creator Pro or Elite. Upgrade in Plans to unlock unlimited coaching.")
            return
        }
        if (profile.aiCreditsRemaining < 1L && !profile.isAdminRole) {
            _coachStreamState.value = ActionUiState.Error("You are out of AI credits. Upgrade your subscription or request credits.")
            return
        }

        val existingHistory = (coachMessagesState.value as? DataUiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _coachStreamState.value = ActionUiState.Loading
            repository.addCoachMessage(currentUserId, "USER", userMessage.trim())
            try {
                val statsSummary = "Tier: ${profile.tier.label}, Total Analyses: ${profile.totalAnalyses}, Avg Viral Score: ${profile.averageScore}/100, Streak: ${profile.streakDays} days"
                val aiRes = aiService.streamCoachReply(
                    userMessage = userMessage.trim(),
                    historyMessages = existingHistory,
                    brandVoice = currentBrandVoice(),
                    creatorStatsSummary = statsSummary,
                    primaryModelName = config.primaryAiModel,
                    fallbackModelName = config.fallbackAiModel,
                    onPartialText = { partial ->
                        _coachStreamState.value = ActionUiState.Streaming(partial)
                    }
                )
                repository.addCoachMessage(currentUserId, "COACH", aiRes.data)
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 1L,
                    feature = "AI_VIRAL_COACH",
                    modelUsed = aiRes.modelUsed,
                    estimatedTokens = aiRes.estimatedTokens
                )
                _coachStreamState.value = ActionUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach timed out", e)
                _coachStreamState.value = ActionUiState.Error("Coach response timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach failed", e)
                repository.recordAiUsageAndStats(
                    userId = currentUserId,
                    creditCost = 0L,
                    feature = "AI_VIRAL_COACH",
                    modelUsed = config.primaryAiModel,
                    estimatedTokens = 0L,
                    status = "ERROR",
                    errorMessage = e.localizedMessage ?: "Coach error"
                )
                _coachStreamState.value = ActionUiState.Error(e.localizedMessage ?: "Coach request failed.")
            }
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch {
            repository.clearCoachChat(currentUserId)
            _coachStreamState.value = ActionUiState.Idle
        }
    }

    fun selectSubscriptionTier(tier: SubscriptionTier) {
        val config = currentConfig()
        val credits = when (tier) {
            SubscriptionTier.FREE -> config.freeMonthlyCredits
            SubscriptionTier.PRO -> config.proMonthlyCredits
            SubscriptionTier.ELITE -> config.eliteMonthlyCredits
        }
        viewModelScope.launch {
            val res = repository.updateSubscriptionTier(currentUserId, tier, credits)
            _bannerMessage.value = if (res.isSuccess) {
                "Activated ${tier.label} ($credits AI credits)."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not update subscription."
            }
        }
    }

    fun updatePrivacy(shareAnalytics: Boolean) {
        viewModelScope.launch {
            repository.updatePrivacyPreference(currentUserId, shareAnalytics)
        }
    }

    fun submitSupportTicket(subject: String, message: String) {
        if (subject.isBlank() || message.isBlank()) {
            _bannerMessage.value = "Please enter both a subject and message."
            return
        }
        val profile = currentUserProfile()
        viewModelScope.launch {
            val res = repository.submitSupportTicket(currentUserId, profile.email, subject, message)
            _bannerMessage.value = if (res.isSuccess) {
                "Support ticket submitted to Redeemed Warrior Owner Team."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit ticket."
            }
        }
    }
}
