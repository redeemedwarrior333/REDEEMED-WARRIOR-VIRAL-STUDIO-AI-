package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.BrandVoiceProfile
import com.example.data.model.CoachMessage
import com.example.data.model.ContentCalendarEntry
import com.example.data.model.CreatorHistoryItem
import com.example.data.model.StudioConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.SupportTicket
import com.example.data.model.TelemetryLog
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudioRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun <T> Flow<T>.logAndRethrowFirestoreErrors(op: OperationType, path: String, expectedUid: String? = null): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- User Profile & Bootstrap ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val isOwnerAdmin = user.email.equals("godsredeemedwarrior@gmail.com", ignoreCase = true) && user.isEmailVerified
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { "Warrior Creator" } ?: "Warrior Creator"),
                    "email" to (user.email.orEmpty().take(120)),
                    "role" to if (isOwnerAdmin) "ADMIN" else "CREATOR",
                    "subscriptionTier" to if (isOwnerAdmin) "ELITE" else "FREE",
                    "accountStatus" to "ACTIVE",
                    "aiCreditsRemaining" to if (isOwnerAdmin) 1000L else 25L,
                    "aiCreditsUsed" to 0L,
                    "totalAnalyses" to 0L,
                    "averageScore" to 0L,
                    "streakDays" to 1L,
                    "weeklyScores" to emptyList<Long>(),
                    "privacyShareAnalytics" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user listener" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun recordAiUsageAndStats(
        userId: String,
        creditCost: Long,
        newAnalysisScore: Int? = null,
        feature: String,
        modelUsed: String,
        estimatedTokens: Long,
        status: String = "SUCCESS",
        errorMessage: String = ""
    ): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            val userSnap = db.collection("users").document(uid).get().await()
            val profile = userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (profile != null) {
                val nextCredits = (profile.aiCreditsRemaining - creditCost).coerceAtLeast(0L)
                val nextUsed = profile.aiCreditsUsed + creditCost
                val updateMap = mutableMapOf<String, Any>(
                    "aiCreditsRemaining" to nextCredits,
                    "aiCreditsUsed" to nextUsed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (newAnalysisScore != null) {
                    val prevTotal = profile.totalAnalyses
                    val nextTotal = prevTotal + 1L
                    val nextAvg = ((profile.averageScore * prevTotal) + newAnalysisScore) / nextTotal
                    val nextWeekly = (profile.weeklyScores + newAnalysisScore.toLong()).takeLast(7)
                    updateMap["totalAnalyses"] = nextTotal
                    updateMap["averageScore"] = nextAvg.coerceIn(0L, 100L)
                    updateMap["weeklyScores"] = nextWeekly
                    updateMap["streakDays"] = (profile.streakDays + 1L).coerceAtLeast(1L)
                }
                db.collection("users").document(uid).update(updateMap).await()
            }

            // Write telemetry log for Admin Usage Analytics & Error Monitoring
            val logId = newDocId("log")
            val costUsd = (estimatedTokens / 1000.0) * 0.0015
            db.collection("telemetryLogs").document(logId).set(
                mapOf(
                    "userId" to uid,
                    "feature" to feature.take(60),
                    "modelUsed" to modelUsed.take(60),
                    "estimatedTokens" to estimatedTokens.coerceAtLeast(0L),
                    "estimatedCostUsd" to costUsd,
                    "status" to status,
                    "errorMessage" to errorMessage.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionTier(
        userId: String,
        tier: SubscriptionTier,
        monthlyCredits: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "subscriptionTier" to tier.name,
                    "aiCreditsRemaining" to monthlyCredits.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacyPreference(userId: String, shareAnalytics: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "privacyShareAnalytics" to shareAnalytics,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Brand Voice ---

    fun observeBrandVoice(userId: String): Flow<BrandVoiceProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/brandVoice/profile"
        emitAll(
            db.collection("users").document(uid).collection("brandVoice").document("profile")
                .snapshots()
                .map { it.toObject(BrandVoiceProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun saveBrandVoice(userId: String, profile: BrandVoiceProfile): Result<Unit> {
        val path = "users/$userId/brandVoice/profile"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(profile.brandName.isNotBlank()) { "Brand name cannot be empty." }
            val docRef = db.collection("users").document(uid).collection("brandVoice").document("profile")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "brandName" to profile.brandName.take(100),
                        "businessDescription" to profile.businessDescription.take(1000),
                        "niche" to profile.niche.take(120),
                        "targetAudience" to profile.targetAudience.take(300),
                        "brandColors" to profile.brandColors.take(160),
                        "toneOfVoice" to profile.toneOfVoice.take(200),
                        "signaturePhrases" to profile.signaturePhrases.take(500),
                        "productsServices" to profile.productsServices.take(800),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "brandName" to profile.brandName.take(100),
                        "businessDescription" to profile.businessDescription.take(1000),
                        "niche" to profile.niche.take(120),
                        "targetAudience" to profile.targetAudience.take(300),
                        "brandColors" to profile.brandColors.take(160),
                        "toneOfVoice" to profile.toneOfVoice.take(200),
                        "signaturePhrases" to profile.signaturePhrases.take(500),
                        "productsServices" to profile.productsServices.take(800),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Creator History ---

    fun observeHistory(userId: String): Flow<List<CreatorHistoryItem>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CreatorHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveHistoryItem(userId: String, item: CreatorHistoryItem): Result<String> {
        val docId = newDocId("hist")
        val path = "users/$userId/history/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeTitle = item.title.ifBlank { "Saved Studio Item" }.take(140)
            db.collection("users").document(uid).collection("history").document(docId).set(
                mapOf(
                    "type" to item.type,
                    "title" to safeTitle,
                    "summary" to item.summary.take(600),
                    "contentBody" to item.contentBody.take(20000),
                    "platform" to item.platform.take(40),
                    "score" to item.score.coerceIn(0L, 100L),
                    "favorite" to item.favorite,
                    "notes" to item.notes.take(2000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHistoryItem(
        userId: String,
        itemId: String,
        title: String,
        notes: String,
        favorite: Boolean
    ): Result<Unit> {
        val path = "users/$userId/history/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(itemId.isNotBlank() && title.isNotBlank())
            db.collection("users").document(uid).collection("history").document(itemId).update(
                mapOf(
                    "title" to title.take(140),
                    "notes" to notes.take(2000),
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryItem(userId: String, itemId: String): Result<Unit> {
        val path = "users/$userId/history/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("history").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Content Calendar ---

    fun observeCalendar(userId: String): Flow<List<ContentCalendarEntry>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/calendar"
        emitAll(
            db.collection("users").document(uid).collection("calendar")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ContentCalendarEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun replaceCalendarPlan(userId: String, entries: List<ContentCalendarEntry>): Result<Unit> {
        val path = "users/$userId/calendar"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val col = db.collection("users").document(uid).collection("calendar")
            val existing = col.get().await()
            val batch = db.batch()
            existing.documents.forEach { batch.delete(it.reference) }
            entries.forEach { entry ->
                val docRef = col.document(newDocId("cal"))
                batch.set(
                    docRef,
                    mapOf(
                        "dayLabel" to entry.dayLabel.ifBlank { "Day" }.take(40),
                        "scheduledDate" to entry.scheduledDate.ifBlank { "Upcoming" }.take(30),
                        "topic" to entry.topic.ifBlank { "Content Idea" }.take(200),
                        "hook" to entry.hook.take(400),
                        "script" to entry.script.take(6000),
                        "caption" to entry.caption.take(2200),
                        "hashtags" to entry.hashtags.take(600),
                        "platform" to entry.platform.ifBlank { "TikTok" }.take(40),
                        "completed" to entry.completed,
                        "reminderEnabled" to entry.reminderEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCalendarEntry(
        userId: String,
        entryId: String,
        completed: Boolean,
        reminderEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId/calendar/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("calendar").document(entryId).update(
                mapOf(
                    "completed" to completed,
                    "reminderEnabled" to reminderEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AI Viral Coach Chat ---

    fun observeCoachMessages(userId: String): Flow<List<CoachMessage>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/coachMessages"
        emitAll(
            db.collection("users").document(uid).collection("coachMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CoachMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addCoachMessage(userId: String, sender: String, message: String): Result<Unit> {
        val docId = newDocId("msg")
        val path = "users/$userId/coachMessages/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("coachMessages").document(docId).set(
                mapOf(
                    "sender" to sender,
                    "message" to message.take(12000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCoachChat(userId: String): Result<Unit> {
        val path = "users/$userId/coachMessages"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val snap = db.collection("users").document(uid).collection("coachMessages").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Studio Global Config ---

    fun observeStudioConfig(): Flow<StudioConfig> = flow {
        requireUserId()
        val path = "appConfig/studio"
        emitAll(
            db.collection("appConfig").document("studio")
                .snapshots()
                .map { snap ->
                    snap.toObject(StudioConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: StudioConfig()
                }
                .logAndRethrowFirestoreErrors(OperationType.GET, path)
        )
    }

    // --- Support Tickets (User-scoped) ---

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "supportTickets"
        emitAll(
            db.collection("supportTickets")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitSupportTicket(userId: String, userEmail: String, subject: String, message: String): Result<Unit> {
        val ticketId = newDocId("tkt")
        val path = "supportTickets/$ticketId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("supportTickets").document(ticketId).set(
                mapOf(
                    "userId" to uid,
                    "userEmail" to userEmail.take(120),
                    "subject" to subject.trim().take(140),
                    "message" to message.trim().take(2000),
                    "status" to "OPEN",
                    "adminReply" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Owner Admin Dashboard Operations ---

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.LIST, "users")
        )
    }

    fun observeAllTicketsAdmin(): Flow<List<SupportTicket>> = flow {
        requireUserId()
        emitAll(
            db.collection("supportTickets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrowFirestoreErrors(OperationType.LIST, "supportTickets")
        )
    }

    fun observeAllTelemetryAdmin(): Flow<List<TelemetryLog>> = flow {
        requireUserId()
        emitAll(
            db.collection("telemetryLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(TelemetryLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrowFirestoreErrors(OperationType.LIST, "telemetryLogs")
        )
    }

    suspend fun adminSaveStudioConfig(config: StudioConfig): Result<Unit> {
        val path = "appConfig/studio"
        return try {
            requireUserId()
            db.collection("appConfig").document("studio").set(
                mapOf(
                    "freePriceUsd" to config.freePriceUsd.coerceAtLeast(0.0),
                    "proPriceUsd" to config.proPriceUsd.coerceAtLeast(0.0),
                    "elitePriceUsd" to config.elitePriceUsd.coerceAtLeast(0.0),
                    "freeMonthlyCredits" to config.freeMonthlyCredits.coerceAtLeast(0L),
                    "proMonthlyCredits" to config.proMonthlyCredits.coerceAtLeast(0L),
                    "eliteMonthlyCredits" to config.eliteMonthlyCredits.coerceAtLeast(0L),
                    "primaryAiModel" to config.primaryAiModel.ifBlank { "gemini-4-hydrogen" }.take(60),
                    "fallbackAiModel" to config.fallbackAiModel.ifBlank { "gemini-3.5-flash-lite" }.take(60),
                    "trendRadarEnabled" to config.trendRadarEnabled,
                    "competitorIntelEnabled" to config.competitorIntelEnabled,
                    "coverPickerEnabled" to config.coverPickerEnabled,
                    "videoComparisonEnabled" to config.videoComparisonEnabled,
                    "maintenanceMode" to config.maintenanceMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserMembership(
        targetUserId: String,
        tier: String,
        credits: Long,
        accountStatus: String
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "subscriptionTier" to tier,
                    "aiCreditsRemaining" to credits.coerceAtLeast(0L),
                    "accountStatus" to accountStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReplyTicket(ticketId: String, status: String, reply: String): Result<Unit> {
        val path = "supportTickets/$ticketId"
        return try {
            requireUserId()
            db.collection("supportTickets").document(ticketId).update(
                mapOf(
                    "status" to status,
                    "adminReply" to reply.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
