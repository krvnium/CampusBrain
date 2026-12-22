package tech.krvnium.campusbrain.domain.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskReminderTest {
    @Test
    fun serializationRoundTripsBeforeDueAndExactTime() {
        val before = TaskReminder.BeforeDue(45, ReminderUnit.MINUTES)
        assertEquals(before, TaskReminder.parse(before.serialize()))

        val exact = TaskReminder.ExactTime(1_725_000_000_000L)
        assertEquals(exact, TaskReminder.parse(exact.serialize()))
    }

    @Test
    fun legacyValuesParseWithoutCrashing() {
        assertEquals(TaskReminder.None, TaskReminder.parse("NONE"))
        assertEquals(TaskReminder.BeforeDue(1, ReminderUnit.HOURS), TaskReminder.parse("ONE_HOUR"))
        assertEquals(TaskReminder.BeforeDue(1, ReminderUnit.DAYS), TaskReminder.parse("ONE_DAY"))
        assertEquals(TaskReminder.BeforeDue(3, ReminderUnit.DAYS), TaskReminder.parse("THREE_DAYS"))
        assertEquals(TaskReminder.BeforeDue(1, ReminderUnit.HOURS), TaskReminder.parse("1h"))
        assertEquals(TaskReminder.BeforeDue(1, ReminderUnit.DAYS), TaskReminder.parse("1d"))
        assertEquals(TaskReminder.BeforeDue(3, ReminderUnit.DAYS), TaskReminder.parse("3d"))
        assertEquals(TaskReminder.None, TaskReminder.parse("unexpected-value"))
    }

    @Test
    fun labelsAreHumanReadable() {
        assertEquals("None", TaskReminder.None.label())
        assertEquals("45 min before", TaskReminder.BeforeDue(45, ReminderUnit.MINUTES).label())
        assertEquals("2 hours before", TaskReminder.BeforeDue(2, ReminderUnit.HOURS).label())
        assertEquals("1 day before", TaskReminder.BeforeDue(1, ReminderUnit.DAYS).label())
    }

    @Test
    fun computeTriggerAtMillisHandlesRelativeAndExactReminders() {
        val due = 10_000_000L
        assertEquals(7_300_000L, TaskReminder.BeforeDue(45, ReminderUnit.MINUTES).computeTriggerAtMillis(due))
        assertEquals(1_725_000_000_000L, TaskReminder.ExactTime(1_725_000_000_000L).computeTriggerAtMillis(due))
        assertNull(TaskReminder.None.computeTriggerAtMillis(due))
        assertNull(TaskReminder.BeforeDue(1, ReminderUnit.HOURS).computeTriggerAtMillis(null))
    }
}
