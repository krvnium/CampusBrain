package tech.krvnium.campusbrain.domain.planner

object PlannerSorting {
    fun confirmedUpcoming(tasks: List<PlannerTask>, nowMillis: Long): List<PlannerTask> =
        tasks.asSequence()
            .filter { it.confirmationStatus == TaskConfirmationStatus.CONFIRMED }
            .filter { it.status != TaskStatus.DISMISSED }
            .filter { it.status == TaskStatus.PENDING || it.dueDateEpoch == null || it.dueDateEpoch >= nowMillis }
            .sortedWith(
                compareBy<PlannerTask> { it.status == TaskStatus.COMPLETED }
                    .thenBy { it.dueDateEpoch == null }
                    .thenBy { it.dueDateEpoch ?: Long.MAX_VALUE }
                    .thenBy { it.id },
            )
            .toList()

    fun needsReview(tasks: List<PlannerTask>): List<PlannerTask> =
        tasks.filter { it.confirmationStatus == TaskConfirmationStatus.PENDING_CONFIRMATION }
            .sortedWith(compareBy<PlannerTask> { it.dueDateEpoch == null }.thenBy { it.dueDateEpoch ?: Long.MAX_VALUE }.thenBy { it.id })
}
