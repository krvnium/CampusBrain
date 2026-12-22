package tech.krvnium.campusbrain.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine as combineFlows
import tech.krvnium.campusbrain.data.local.AttendanceRecordDao
import tech.krvnium.campusbrain.data.local.AttendanceRecordEntity
import tech.krvnium.campusbrain.data.local.SubjectDao
import tech.krvnium.campusbrain.data.local.SubjectEntity
import tech.krvnium.campusbrain.domain.attendance.AttendanceCalculator
import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordItem
import tech.krvnium.campusbrain.domain.attendance.AttendanceRecordStatus
import tech.krvnium.campusbrain.domain.attendance.AttendanceRepository
import tech.krvnium.campusbrain.domain.attendance.SubjectSummary

class AttendanceRepositoryImpl(
    private val subjectDao: SubjectDao,
    private val recordDao: AttendanceRecordDao,
) : AttendanceRepository {
    override fun observeSubjects(): Flow<List<SubjectSummary>> =
        combineFlows(subjectDao.observeAll(), recordDao.observeAll()) { subjects, records ->
            val recordsBySubject = records.groupBy { it.subjectId }

            subjects.map { subject ->
                val target = subject.attendanceTarget ?: 75.0
                val subjectRecords = recordsBySubject[subject.id].orEmpty()
                val attended = subjectRecords.count { it.status == AttendanceRecordStatus.ATTENDED.name }
                val missed = subjectRecords.count { it.status == AttendanceRecordStatus.MISSED.name }
                val totalHeld = attended + missed

                SubjectSummary(
                    id = subject.id,
                    name = subject.name,
                    target = target,
                    summary = AttendanceCalculator.calculate(attended, totalHeld, target),
                )
            }
        }

    override fun observeRecords(subjectId: Long): Flow<List<AttendanceRecordItem>> =
        recordDao.observeForSubject(subjectId).map { records ->
            records.map { it.toDomain() }
        }

    override suspend fun addSubject(name: String, target: Double): Long =
        subjectDao.insert(SubjectEntity(name = name.trim(), attendanceTarget = target))

    override suspend fun updateSubject(id: Long, name: String, target: Double) {
        val existing = subjectDao.findById(id) ?: return
        subjectDao.update(existing.copy(name = name.trim(), attendanceTarget = target))
    }

    override suspend fun deleteSubject(id: Long) {
        val subject = subjectDao.findById(id) ?: return
        subjectDao.delete(subject)
    }

    override suspend fun addRecord(subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long) {
        recordDao.insert(AttendanceRecordEntity(subjectId = subjectId, classDateEpoch = dateEpoch, status = status.name))
    }

    override suspend fun updateRecord(id: Long, subjectId: Long, status: AttendanceRecordStatus, dateEpoch: Long) {
        recordDao.update(AttendanceRecordEntity(id = id, subjectId = subjectId, classDateEpoch = dateEpoch, status = status.name))
    }

    override suspend fun deleteRecord(id: Long) {
        recordDao.deleteById(id)
    }
}

private fun AttendanceRecordEntity.toDomain(): AttendanceRecordItem = AttendanceRecordItem(
    id = id,
    subjectId = subjectId,
    classDateEpoch = classDateEpoch,
    status = AttendanceRecordStatus.valueOf(status),
)
