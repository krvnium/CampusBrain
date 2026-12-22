package tech.krvnium.campusbrain.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeadlineNotificationTextFormatterTest {
    @Test
    fun formatterUsesTrimmedDescriptionAndIncludesDueAndSource() {
        val formatted = DeadlineNotificationTextFormatter.format(
            title = "Submit project",
            description = "  Final report and slides  ",
            dueDateEpoch = 1_767_000_000_000L,
            sourceReference = "Syllabus.pdf page 12",
            locale = java.util.Locale.US,
        )

        assertEquals("Final report and slides", formatted.contentText)
        assertTrue(formatted.bigText.contains("Final report and slides"))
        assertTrue(formatted.bigText.contains("Due "))
        assertTrue(formatted.bigText.contains("Syllabus.pdf page 12"))
    }

    @Test
    fun blankDescriptionFallsBackToHumanReadableDueTime() {
        val formatted = DeadlineNotificationTextFormatter.format(
            title = "Exam",
            description = "   ",
            dueDateEpoch = 1_767_000_000_000L,
            sourceReference = null,
            locale = java.util.Locale.US,
        )

        assertTrue(formatted.contentText.startsWith("Due "))
        assertTrue(formatted.bigText.startsWith("Due "))
    }

    @Test
    fun formattedTextNeverContainsRawEpochOrTaskId() {
        val epoch = 1_767_123_456_789L
        val formatted = DeadlineNotificationTextFormatter.format(
            title = "Deadline",
            description = "Bring the printed draft",
            dueDateEpoch = epoch,
            sourceReference = "Course guide",
            taskId = 987654321L,
            locale = java.util.Locale.US,
        )

        val allText = formatted.contentText + formatted.subText.orEmpty() + formatted.bigText
        assertFalse(allText.contains(epoch.toString()))
        assertFalse(allText.contains("987654321"))
    }
}
