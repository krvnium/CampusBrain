package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskDeduplicatorTest {
    private fun task(id: Long, title: String, due: Long? = 1000L): PlannerTask = PlannerTask(
        id = id,
        title = title,
        description = null,
        dueDateEpoch = due,
        rawDateText = null,
        sourceReference = null,
        status = TaskStatus.PENDING,
        confirmationStatus = TaskConfirmationStatus.CONFIRMED,
        reminderPreference = ReminderPreference.NONE,
    )

    @Test fun normalizedTitlesAndNearbyDueDatesFlagDuplicates() {
        val tasks = listOf(
            task(1, "  Submit—Final  Exam!! ", 1000L),
            task(2, "submit final exam", 1000L + 60L * 60L * 1000L),
        )
        assertEquals(setOf(1L to 2L), TaskDeduplicator.findDuplicates(tasks))
    }

    @Test fun distantDatesDoNotFlagDuplicate() {
        val tasks = listOf(task(1, "Exam notice", 1000L), task(2, "Exam notice", 1000L + 3L * 24L * 60L * 60L * 1000L))
        assertEquals(emptySet<Pair<Long, Long>>(), TaskDeduplicator.findDuplicates(tasks))
    }

    @Test fun punctuationOnlyTitlesAndNullDatesStaySafe() {
        val tasks = listOf(task(1, "---", null), task(2, "!!!", null))
        assertEquals(emptySet<Pair<Long, Long>>(), TaskDeduplicator.findDuplicates(tasks))
    }
}
