package tech.krvnium.campusbrain.domain.attendance

enum class AttendanceStatus { SAFE, WARNING, BELOW_TARGET }

data class AttendanceSummary(
    val attended: Int,
    val totalHeld: Int,
    val percentage: Double,
    val target: Double,
    val classesNeeded: Int,
    val safeToMiss: Int,
    val status: AttendanceStatus,
)

object AttendanceCalculator {
    fun percentage(attended: Int, totalHeld: Int): Double {
        require(attended >= 0) { "Attended count cannot be negative." }
        require(totalHeld >= 0) { "Held count cannot be negative." }
        require(attended <= totalHeld) { "Attended cannot exceed held classes." }
        return if (totalHeld == 0) 0.0 else (attended.toDouble() / totalHeld.toDouble()) * 100.0
    }

    fun calculate(attended: Int, totalHeld: Int, target: Double): AttendanceSummary {
        val safeTarget = target.coerceIn(0.0, 100.0)
        val current = percentage(attended, totalHeld)
        val status = classify(current, safeTarget)
        return AttendanceSummary(
            attended = attended,
            totalHeld = totalHeld,
            percentage = current,
            target = safeTarget,
            classesNeeded = classesNeeded(attended, totalHeld, safeTarget),
            safeToMiss = safeToMiss(attended, totalHeld, safeTarget),
            status = status,
        )
    }

    fun classesNeeded(attended: Int, totalHeld: Int, target: Double): Int {
        require(attended >= 0 && totalHeld >= attended) { "Invalid attendance counts." }
        val targetHundredths = targetHundredths(target)
        if (targetHundredths == 0) return 0
        if (meetsTarget(attended, totalHeld, targetHundredths)) return 0
        if (targetHundredths == 10_000) return Int.MAX_VALUE

        var needed = 1L
        while (needed <= Int.MAX_VALUE.toLong()) {
            val projectedAttended = attended.toLong() + needed
            val projectedHeld = totalHeld.toLong() + needed
            if (projectedAttended * 10_000L >= targetHundredths.toLong() * projectedHeld) {
                return needed.toInt()
            }
            needed += 1
        }
        return Int.MAX_VALUE
    }

    fun safeToMiss(attended: Int, totalHeld: Int, target: Double): Int {
        require(attended >= 0 && totalHeld >= attended) { "Invalid attendance counts." }
        val targetHundredths = targetHundredths(target)
        if (totalHeld == 0) return 0

        var misses = 0L
        while (misses <= Int.MAX_VALUE.toLong()) {
            val projectedHeld = totalHeld.toLong() + misses
            val left = attended.toLong() * 10_000L
            val right = targetHundredths.toLong() * projectedHeld
            if (left < right) return misses.toInt().coerceAtLeast(0).let { if (it == 0) 0 else it - 1 }
            misses += 1
        }
        return Int.MAX_VALUE
    }

    fun project(attended: Int, totalHeld: Int, attending: Int, missing: Int, target: Double): Double {
        require(attending >= 0) { "Attending count cannot be negative." }
        require(missing >= 0) { "Missing count cannot be negative." }
        val projectedAttended = attended + attending
        val projectedHeld = totalHeld + attending + missing
        return if (projectedHeld == 0) 0.0 else projectedAttended.toDouble() / projectedHeld.toDouble() * 100.0
    }

    private fun targetHundredths(target: Double): Int =
        (target.coerceIn(0.0, 100.0) * 100.0).toLong().toInt()

    private fun meetsTarget(attended: Int, totalHeld: Int, targetHundredths: Int): Boolean {
        if (totalHeld == 0) return targetHundredths == 0
        return attended.toLong() * 10_000L >= targetHundredths.toLong() * totalHeld.toLong()
    }

    fun classify(percentage: Double, target: Double): AttendanceStatus {
        val safeTarget = target.coerceIn(0.0, 100.0)
        return when {
            percentage >= safeTarget -> AttendanceStatus.SAFE
            percentage >= safeTarget - 5.0 -> AttendanceStatus.WARNING
            else -> AttendanceStatus.BELOW_TARGET
        }
    }
}
