package tech.krvnium.campusbrain.data.notifications

import java.text.SimpleDateFormat
import java.util.Locale

object DeadlineNotificationTextFormatter {
    data class FormattedText(
        val contentText: String,
        val subText: String?,
        val bigText: String,
    )

    fun format(
        title: String,
        description: String?,
        dueDateEpoch: Long?,
        sourceReference: String?,
        taskId: Long? = null,
        locale: Locale = Locale.getDefault(),
    ): FormattedText {
        val dueText = dueDateEpoch?.let { epoch ->
            "Due ${SimpleDateFormat("MMM d, h:mm a", locale).format(epoch)}"
        } ?: "Due time unavailable"
        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        val contentText = cleanDescription ?: dueText

        val expandedParts = buildList {
            if (cleanDescription != null) add(cleanDescription)
            add(dueText)
            sourceReference?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Source: $it") }
        }

        return FormattedText(
            contentText = contentText,
            subText = if (cleanDescription != null) dueText else null,
            bigText = expandedParts.joinToString("\n"),
        )
    }
}
