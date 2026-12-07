package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.StudioConfig
import com.example.data.model.SupportTicket
import com.example.data.model.TelemetryLog
import com.example.data.model.UserProfile
import com.example.data.repository.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: StudioRepository
) : ViewModel() {

    private companion object {
        const val TAG = "AdminVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toSafeAdminState(label: String): StateFlow<DataUiState<T>> =
        this.map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Admin stream failed ($label)", root)
                emit(DataUiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val allUsersState: StateFlow<DataUiState<List<UserProfile>>> =
        repository.observeAllUsersAdmin().toSafeAdminState("allUsers")

    val allTicketsState: StateFlow<DataUiState<List<SupportTicket>>> =
        repository.observeAllTicketsAdmin().toSafeAdminState("allTickets")

    val telemetryState: StateFlow<DataUiState<List<TelemetryLog>>> =
        repository.observeAllTelemetryAdmin().toSafeAdminState("telemetryLogs")

    private val _adminToast = MutableStateFlow<String?>(null)
    val adminToast: StateFlow<String?> = _adminToast.asStateFlow()

    fun clearToast() {
        _adminToast.value = null
    }

    fun saveStudioConfig(config: StudioConfig) {
        viewModelScope.launch {
            val res = repository.adminSaveStudioConfig(config)
            _adminToast.value = if (res.isSuccess) {
                "Studio pricing, models & feature flags updated."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update Studio config."
            }
        }
    }

    fun updateUserMembership(targetUserId: String, tier: String, credits: Long, status: String) {
        viewModelScope.launch {
            val res = repository.adminUpdateUserMembership(targetUserId, tier, credits, status)
            _adminToast.value = if (res.isSuccess) {
                "Updated user membership & credits."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update user."
            }
        }
    }

    fun replyTicket(ticketId: String, status: String, reply: String) {
        viewModelScope.launch {
            val res = repository.adminReplyTicket(ticketId, status, reply)
            _adminToast.value = if (res.isSuccess) {
                "Support ticket updated."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to reply."
            }
        }
    }
}
