package tech.krvnium.campusbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AcademicScopeGuardTest {
    @Test
    fun blocksTutoringPrompts() {
        listOf(
            "teach me module 2",
            "teach the syllabus",
            "solve my assignment",
            "explain how transistors work in detail",
        ).forEach { query ->
            assertEquals(query, AcademicScopeDecision.BlockedTutoring::class, AcademicScopeGuard.evaluate(query)::class)
        }
    }

    @Test
    fun allowsDocumentAndSyllabusInspectionQueries() {
        listOf(
            "explain what's in this topic",
            "what subtopics are in unit 2?",
            "when is the mid-sem exam?",
            "list topics in the syllabus",
        ).forEach { query ->
            assertEquals(query, AcademicScopeDecision.Allowed, AcademicScopeGuard.evaluate(query))
        }
    }
}
