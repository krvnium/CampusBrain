package tech.krvnium.campusbrain.domain.retrieval

import org.junit.Assert.assertEquals
import org.junit.Test

class CosineSimilarityTest {
    @Test
    fun identicalVectorsHaveSimilarityOne() {
        assertEquals(1f, CosineSimilarity.calculate(floatArrayOf(1f, 2f), floatArrayOf(1f, 2f)), 0.000001f)
    }

    @Test
    fun orthogonalVectorsHaveSimilarityZero() {
        assertEquals(0f, CosineSimilarity.calculate(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 0f)
    }

    @Test
    fun oppositeVectorsHaveSimilarityNegativeOne() {
        assertEquals(-1f, CosineSimilarity.calculate(floatArrayOf(2f, -1f), floatArrayOf(-2f, 1f)), 0.000001f)
    }

    @Test
    fun zeroOrMismatchedVectorsHaveSimilarityZero() {
        assertEquals(0f, CosineSimilarity.calculate(floatArrayOf(0f, 0f), floatArrayOf(1f, 2f)), 0f)
        assertEquals(0f, CosineSimilarity.calculate(floatArrayOf(1f), floatArrayOf(1f, 2f)), 0f)
        assertEquals(0f, CosineSimilarity.calculate(floatArrayOf(), floatArrayOf()), 0f)
    }
}
