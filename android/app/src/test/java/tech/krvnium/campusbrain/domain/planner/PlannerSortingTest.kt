package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Test

class PlannerSortingTest {
    private fun task(id: Long, due: Long?, status: TaskStatus = TaskStatus.PENDING, confirmation: TaskConfirmationStatus = TaskConfirmationStatus.CONFIRMED): PlannerTask = PlannerTask(
        id = id,
        title = "Task $id",
        description = null,
        dueDateEpoch = due,
        rawDateText = null,
        sourceReference = null,
        status = status,
        confirmationStatus = confirmation,
        reminderPreference = ReminderPreference.NONE,
    )

    @Test fun confirmedUpcomingIsChronologicalAndExcludesPendingDismissed() {
        val tasks = listOf(
            task(1, 3000L),
            task(2, null),
            task(3, 1000L),
            task(4, 2000L, TaskStatus.DISMISSED),
            task(5, 500L, TaskStatus.PENDING, TaskConfirmationStatus.PENDING_CONFIRMATION),
        )
        assertEquals(listOf(3L, 1L, 2L), PlannerSorting.confirmedUpcoming(tasks, 0L).map { it.id })
    }

    @Test fun needsReviewKeepsRawDateAndSourceWithoutChangingIt() {
        val pending = task(7, null, confirmation = TaskConfirmationStatus.PENDING_CONFIRMATION).copy(rawDateText = "next Friday", sourceReference = "Notice.pdf p. 2")
        val needsReview = PlannerSorting.needsReview(listOf(pending))
        assertEquals(1, needsReview.size)
        assertEquals("next Friday", needsReview.single().rawDateText)
        assertEquals("Notice.pdf p. 2", needsReview.single().sourceReference)
    }
}
