package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTriggerCalculatorTest {
    private val hour = 60L * 60L * 1000L
    private val day = 24L * hour

    @Test
    fun schedulesOneHourBefore() {
        val now = 1_000L
        val due = now + 2L * hour
        assertEquals(hour, ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.ONE_HOUR, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, now))
    }

    @Test
    fun schedulesOneDayBefore() {
        val now = 1_000L
        val due = now + 2L * day
        assertEquals(day, ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.ONE_DAY, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, now))
    }

    @Test
    fun schedulesThreeDaysBefore() {
        val now = 5_000L
        val due = now + 4L * day
        assertEquals(day, ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.THREE_DAYS, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, now))
    }

    @Test
    fun returnsNullForNoneAndMissingDueDate() {
        assertNull(ReminderTriggerCalculator.computeTriggerDelayMillis(100_000L, ReminderPreference.NONE, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, 1_000L))
        assertNull(ReminderTriggerCalculator.computeTriggerDelayMillis(null, ReminderPreference.ONE_HOUR, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, 1_000L))
    }

    @Test
    fun returnsNullForPendingCompletedOrPastTask() {
        val due = 100_000L
        assertNull(ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.ONE_HOUR, TaskConfirmationStatus.PENDING_CONFIRMATION, TaskStatus.PENDING, 1_000L))
        assertNull(ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.ONE_HOUR, TaskConfirmationStatus.CONFIRMED, TaskStatus.COMPLETED, 1_000L))
        assertNull(ReminderTriggerCalculator.computeTriggerDelayMillis(due, ReminderPreference.ONE_HOUR, TaskConfirmationStatus.CONFIRMED, TaskStatus.PENDING, 200_000L))
    }
}
