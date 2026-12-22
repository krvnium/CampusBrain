package tech.krvnium.campusbrain.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.domain.attendance.AttendanceCalculator
import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordStatus
import tech.krvnium.campusbrain.domain.attendance.AttendanceRepository

class AttendanceViewModel(
    private val repository: AttendanceRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()

    private var recordsJob: Job? = null

    init {
        observeSubjects()
    }

    fun observeSubjects() {
        viewModelScope.launch {
            repository.observeSubjects()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = throwable.message)
                    }
                }
                .collect { subjects ->
                    val selectedId = _uiState.value.selectedSubjectId
                        ?.takeIf { id -> subjects.any { it.id == id } }
                        ?: subjects.firstOrNull()?.id

                    _uiState.update {
                        it.copy(
                            subjects = subjects,
                            selectedSubjectId = selectedId,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }

                    if (selectedId != null) {
                        observeRecords(selectedId)
                        refreshProjection()
                    } else {
                        recordsJob?.cancel()
                        _uiState.update { it.copy(records = emptyList(), projectedPercentage = null) }
                    }
                }
        }
    }

    fun selectSubject(subjectId: Long) {
        if (_uiState.value.selectedSubjectId == subjectId) return
        _uiState.update {
            it.copy(
                selectedSubjectId = subjectId,
                whatIfAttending = 0,
                whatIfMissing = 0,
                projectedPercentage = null,
            )
        }
        observeRecords(subjectId)
        refreshProjection()
    }

    fun addSubject(name: String, target: Double) {
        viewModelScope.launch {
            runMutation {
                repository.addSubject(name, target)
            }
        }
    }

    fun updateSubject(id: Long, name: String, target: Double) {
        viewModelScope.launch {
            runMutation {
                repository.updateSubject(id, name, target)
            }
        }
    }

    fun deleteSubject(id: Long) {
        viewModelScope.launch {
            runMutation {
                repository.deleteSubject(id)
                if (_uiState.value.selectedSubjectId == id) {
                    recordsJob?.cancel()
                    _uiState.update {
                        it.copy(selectedSubjectId = null, records = emptyList(), projectedPercentage = null)
                    }
                }
            }
        }
    }

    fun quickAddAttended(subjectId: Long, dateEpoch: Long) {
        addRecord(subjectId, AttendanceRecordStatus.ATTENDED, dateEpoch)
    }

    fun quickAddMissed(subjectId: Long, dateEpoch: Long) {
        addRecord(subjectId, AttendanceRecordStatus.MISSED, dateEpoch)
    }

    fun addRecord(subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long) {
        viewModelScope.launch {
            runMutation {
                repository.addRecord(subjectId, status, dateEpoch)
            }
        }
    }

    fun updateRecord(id: Long, subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long) {
        viewModelScope.launch {
            runMutation {
                repository.updateRecord(id, subjectId, status, dateEpoch)
            }
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            runMutation {
                repository.deleteRecord(id)
            }
        }
    }

    fun setWhatIf(attending: Int, missing: Int) {
        val safeAttending = attending.coerceAtLeast(0)
        val safeMissing = missing.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                whatIfAttending = safeAttending,
                whatIfMissing = safeMissing,
            )
        }
        refreshProjection()
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun observeRecords(subjectId: Long) {
        recordsJob?.cancel()
        recordsJob = viewModelScope.launch {
            repository.observeRecords(subjectId)
                .catch { throwable ->
                    _uiState.update { it.copy(errorMessage = throwable.message) }
                }
                .collect { records ->
                    _uiState.update { it.copy(records = records) }
                }
        }
    }

    private fun refreshProjection() {
        val state = _uiState.value
        val subject = state.subjects.firstOrNull { it.id == state.selectedSubjectId } ?: run {
            _uiState.update { it.copy(projectedPercentage = null) }
            return
        }

        val projected = AttendanceCalculator.project(
            attended = subject.summary.attended,
            totalHeld = subject.summary.totalHeld,
            attending = state.whatIfAttending,
            missing = state.whatIfMissing,
            target = subject.target,
        )
        _uiState.update { it.copy(projectedPercentage = projected) }
    }

    private suspend fun runMutation(block: suspend () -> Unit) {
        try {
            block()
            refreshProjection()
            _uiState.update { it.copy(errorMessage = null) }
        } catch (throwable: Throwable) {
            _uiState.update { it.copy(errorMessage = throwable.message) }
        }
    }
}
