package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskDeduplicatorTest {
    @Test
    fun normalizeTitle_handlesPunctuationAndCase() {
        assertEquals("final exam", TaskDeduplicator.normalizeTitle("  FINAL  — Exam!! "))
    }

    @Test
    fun findDuplicates_findsNormalizedTitlesWithinWindow() {
        val first = task(1, "Submit Project", 1_000L)
        val second = task(2, "submit  project!!!", 2_000L)

        assertEquals(setOf(1L to 2L), TaskDeduplicator.findDuplicates(listOf(first, second), 24L * 60L * 60L * 1000L))
    }

    @Test
    fun findDuplicates_ignoresCompletedAndDismissedTasks() {
        val completed = task(1, "Lab", 1_000L, TaskStatus.COMPLETED)
        val dismissed = task(2, "Lab", 2_000L, TaskStatus.DISMISSED)

        assertTrue(TaskDeduplicator.findDuplicates(listOf(completed, dismissed)).isEmpty())
    }

    private fun task(
        id: Long,
        title: String,
        dueDateEpoch: Long,
        status: TaskStatus = TaskStatus.PENDING,
    ) = PlannerTask(
        id = id,
        title = title,
        description = null,
        dueDateEpoch = dueDateEpoch,
        rawDateText = null,
        sourceReference = null,
        status = status,
        confirmationStatus = TaskConfirmationStatus.CONFIRMED,
        reminderPreference = ReminderPreference.NONE,
    )
}
