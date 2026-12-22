package tech.krvnium.campusbrain.ui.attendance

import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordItem
import tech.krvnium.campusbrain.domain.attendance.SubjectSummary

data class AttendanceUiState(
    val subjects: List<SubjectSummary> = emptyList(),
    val selectedSubjectId: Long? = null,
    val records: List<AttendanceRecordItem> = emptyList(),
    val whatIfAttending: Int = 0,
    val whatIfMissing: Int = 0,
    val projectedPercentage: Double? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)
