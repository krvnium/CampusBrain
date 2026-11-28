package tech.krvnium.campusbrain.domain.planner

import java.util.Locale

object TaskDeduplicator {
    fun normalizeTitle(title: String): String =
        title.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    fun findDuplicates(
        tasks: List<PlannerTask>,
        dueDateWindowMillis: Long = 24L * 60L * 60L * 1000L,
    ): Set<Pair<Long, Long>> {
        val active = tasks.filter {
            it.status != TaskStatus.DISMISSED && it.status != TaskStatus.COMPLETED
        }
        val duplicates = mutableSetOf<Pair<Long, Long>>()
        for (index in active.indices) {
            val first = active[index]
            val firstTitle = normalizeTitle(first.title)
            val firstDue = first.dueDateEpoch
            for (otherIndex in index + 1 until active.size) {
                val second = active[otherIndex]
                val secondDue = second.dueDateEpoch
                if (firstTitle.isBlank() || firstTitle != normalizeTitle(second.title)) continue
                if (firstDue == null || secondDue == null) continue
                val difference = kotlin.math.abs(firstDue - secondDue)
                if (difference <= dueDateWindowMillis) {
                    duplicates += if (first.id <= second.id) first.id to second.id else second.id to first.id
                }
            }
        }
        return duplicates
    }
}
