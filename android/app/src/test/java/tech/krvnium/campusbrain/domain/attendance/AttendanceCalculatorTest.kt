package tech.krvnium.campusbrain.domain.attendance

import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceCalculatorTest {
    @Test fun zeroClassesIsZeroWithSafeTargetZero() {
        val summary = AttendanceCalculator.calculate(attended = 0, totalHeld = 0, target = 75.0)
        assertEquals(0.0, summary.percentage, 0.0001)
        assertEquals(AttendanceStatus.BELOW_TARGET, summary.status)
    }

    @Test fun exact75BoundaryIsSafeAndRecoveryRequiresZero() {
        val summary = AttendanceCalculator.calculate(attended = 3, totalHeld = 4, target = 75.0)
        assertEquals(75.0, summary.percentage, 0.0001)
        assertEquals(AttendanceStatus.SAFE, summary.status)
        assertEquals(0, AttendanceCalculator.classesNeeded(3, 4, 75.0))
    }

    @Test fun recoveryMathReturnsMinimumConsecutiveClasses() {
        assertEquals(4, AttendanceCalculator.classesNeeded(attended = 2, totalHeld = 4, target = 75.0))
        assertEquals(12, AttendanceCalculator.classesNeeded(attended = 3, totalHeld = 8, target = 75.0))
    }

    @Test fun missBufferUsesMaximumConsecutiveMisses() {
        assertEquals(0, AttendanceCalculator.safeToMiss(attended = 3, totalHeld = 4, target = 75.0))
        assertEquals(1, AttendanceCalculator.safeToMiss(attended = 6, totalHeld = 7, target = 75.0))
    }

    @Test fun whatIfAttendanceAndMissesProjectPercentage() {
        assertEquals(80.0, AttendanceCalculator.project(attended = 3, totalHeld = 4, attending = 1, missing = 0, target = 75.0), 0.0001)
        assertEquals(60.0, AttendanceCalculator.project(attended = 3, totalHeld = 4, attending = 0, missing = 1, target = 75.0), 0.0001)
    }

    @Test fun statusHasSafeWarningAndBelowTargetBands() {
        assertEquals(AttendanceStatus.SAFE, AttendanceCalculator.calculate(8, 10, 75.0).status)
        assertEquals(AttendanceStatus.WARNING, AttendanceCalculator.calculate(72, 100, 75.0).status)
        assertEquals(AttendanceStatus.BELOW_TARGET, AttendanceCalculator.calculate(69, 100, 75.0).status)
    }

    @Test fun invalidCountsAndTargetAreRejectedOrClampedSafely() {
        assertEquals(0.0, AttendanceCalculator.calculate(attended = 0, totalHeld = 0, target = 0.0).percentage, 0.0001)
        assertEquals(AttendanceStatus.SAFE, AttendanceCalculator.calculate(attended = 0, totalHeld = 0, target = 0.0).status)
    }
}
