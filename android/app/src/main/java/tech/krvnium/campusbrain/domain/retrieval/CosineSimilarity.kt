package tech.krvnium.campusbrain.domain.retrieval

import kotlin.math.sqrt

object CosineSimilarity {
    fun calculate(left: FloatArray, right: FloatArray): Float {
        if (left.isEmpty() || left.size != right.size) return 0f

        var dot = 0.0
        var leftMagnitudeSquared = 0.0
        var rightMagnitudeSquared = 0.0
        for (index in left.indices) {
            val a = left[index].toDouble()
            val b = right[index].toDouble()
            if (!a.isFinite() || !b.isFinite()) return 0f
            dot += a * b
            leftMagnitudeSquared += a * a
            rightMagnitudeSquared += b * b
        }
        if (leftMagnitudeSquared == 0.0 || rightMagnitudeSquared == 0.0) return 0f

        val similarity = dot / (sqrt(leftMagnitudeSquared) * sqrt(rightMagnitudeSquared))
        return if (similarity.isFinite()) similarity.coerceIn(-1.0, 1.0).toFloat() else 0f
    }
}
