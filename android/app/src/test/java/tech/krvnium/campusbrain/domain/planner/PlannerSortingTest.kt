package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Test

class PlannerSortingTest {
    @Test
    fun confirmedUpcoming_sortsChronologicallyAndExcludesDismissed() {
        val tasks = listOf(
            task(1, "Later", 300L),
            task(2, "Dismissed", 100L, TaskStatus.PENDING, TaskConfirmationStatus.CONFIRMED).copy(status = TaskStatus.DISMISSED),
            task(3, "Soon", 200L),
        )

        assertEquals(listOf(3L, 1L), PlannerSorting.confirmedUpcoming(tasks, nowMillis = 50L).map { it.id })
    }

    @Test
    fun needsReview_sortsPendingConfirmationChronologically() {
        val tasks = listOf(
            task(1, "Later", 300L, confirmationStatus = TaskConfirmationStatus.PENDING_CONFIRMATION),
            task(2, "Soon", 200L, confirmationStatus = TaskConfirmationStatus.PENDING_CONFIRMATION),
        )

        assertEquals(listOf(2L, 1L), PlannerSorting.needsReview(tasks).map { it.id })
    }

    private fun task(
        id: Long,
        title: String,
        dueDateEpoch: Long,
        status: TaskStatus = TaskStatus.PENDING,
        confirmationStatus: TaskConfirmationStatus = TaskConfirmationStatus.CONFIRMED,
    ) = PlannerTask(
        id = id,
        title = title,
        description = null,
        dueDateEpoch = dueDateEpoch,
        rawDateText = null,
        sourceReference = null,
        status = status,
        confirmationStatus = confirmationStatus,
        reminderPreference = ReminderPreference.NONE,
    )
}
