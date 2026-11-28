package tech.krvnium.campusbrain.domain.attendance

data class SubjectSummary(
    val id: Long,
    val name: String,
    val target: Double,
    val summary: AttendanceSummary,
)

data class AttendanceRecordItem(
    val id: Long,
    val subjectId: Long,
    val classDateEpoch: Long,
    val status: AttendanceRecordStatus,
)

enum class AttendanceRecordStatus { ATTENDED, MISSED, CANCELLED }

interface AttendanceRepository {
    fun observeSubjects(): kotlinx.coroutines.flow.Flow<List<SubjectSummary>>
    fun observeRecords(subjectId: Long): kotlinx.coroutines.flow.Flow<List<AttendanceRecordItem>>
    suspend fun addSubject(name: String, target: Double): Long
    suspend fun updateSubject(id: Long, name: String, target: Double)
    suspend fun deleteSubject(id: Long)
    suspend fun addRecord(subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long)
    suspend fun updateRecord(id: Long, subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long)
    suspend fun deleteRecord(id: Long)
}
