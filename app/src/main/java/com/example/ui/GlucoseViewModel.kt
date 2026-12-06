package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GlucoseReading
import com.example.data.GlucoseRepository
import com.example.data.GlucoseUnit
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class GlucoseViewModel(
    private val repository: GlucoseRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedRange = MutableStateFlow(TimeRangeFilter.FOURTEEN_DAYS)
    val selectedRange: StateFlow<TimeRangeFilter> = _selectedRange.asStateFlow()

    private val _selectedContextFilter = MutableStateFlow<MealContext?>(null)
    val selectedContextFilter: StateFlow<MealContext?> = _selectedContextFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val readingsState: StateFlow<UiState<List<GlucoseReading>>> =
        repository.observeReadings(currentUserId)
            .map<List<GlucoseReading>, UiState<List<GlucoseReading>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing glucose readings", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load blood sugar readings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UserGlucoseSettings> =
        repository.observeSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing glucose settings; falling back to defaults", firestoreError ?: error)
                emit(UserGlucoseSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UserGlucoseSettings(userId = currentUserId)
            )

    val metricsState: StateFlow<UiState<GlucoseDashboardMetrics>> =
        combine(
            readingsState,
            settingsState,
            _selectedRange,
            _selectedContextFilter
        ) { readingsUi, settings, range, contextFilter ->
            when (readingsUi) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(readingsUi.message)
                is UiState.Success -> UiState.Success(
                    computeGlucoseMetrics(
                        readings = readingsUi.data,
                        settings = settings,
                        range = range,
                        contextFilter = contextFilter
                    )
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun selectRange(range: TimeRangeFilter) {
        _selectedRange.value = range
    }

    fun selectContextFilter(context: MealContext?) {
        _selectedContextFilter.value = context
    }

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun addReading(
        valueMgDl: Int,
        context: MealContext,
        note: String?,
        recordedAtMillis: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addReading(
                userId = currentUserId,
                valueMgDl = valueMgDl,
                context = context,
                note = note,
                recordedAtMillis = recordedAtMillis
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Reading logged"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not save reading"
            }
        }
    }

    fun updateReading(
        readingId: String,
        valueMgDl: Int,
        context: MealContext,
        note: String?,
        recordedAtMillis: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateReading(
                userId = currentUserId,
                readingId = readingId,
                valueMgDl = valueMgDl,
                context = context,
                note = note,
                recordedAtMillis = recordedAtMillis
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Reading updated"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not update reading"
            }
        }
    }

    fun deleteReading(readingId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteReading(currentUserId, readingId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Reading deleted"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not delete reading"
            }
        }
    }

    fun saveSettings(
        unit: GlucoseUnit,
        targetLowMgDl: Int,
        targetHighMgDl: Int,
        fastingTargetHighMgDl: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveSettings(
                userId = currentUserId,
                unit = unit,
                targetLowMgDl = targetLowMgDl,
                targetHighMgDl = targetHighMgDl,
                fastingTargetHighMgDl = fastingTargetHighMgDl
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Target settings saved"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not save settings"
            }
        }
    }

    private companion object {
        const val TAG = "GlucoseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
