package tech.krvnium.campusbrain.domain.ai

sealed interface AcademicScopeDecision {
    data object Allowed : AcademicScopeDecision

    data class BlockedTutoring(val reason: String) : AcademicScopeDecision
}

object AcademicScopeGuard {
    private val explicitTutoringPatterns = listOf(
        Regex("\\bteach\\b"),
        Regex("\\btutor\\b"),
        Regex("\\b(?:give|deliver|provide|start|do)\\b.*\\blecture\\b"),
        Regex("\\blecture\\s+me\\b"),
        Regex("\\bderive\\b"),
        Regex("\\bsolve\\b"),
        Regex("\\bwrite\\b.*\\bessay\\b"),
        Regex("\\bexplain\\s+how\\b"),
        Regex("\\bexplain\\b.*\\bin\\s+detail\\b"),
    )
    private val documentInspectionPatterns = listOf(
        Regex("\\bwhat(?:'s|\\s+is)\\s+in\\b"),
        Regex("\\bsubtopics?\\b"),
        Regex("\\btopics?\\s+covered\\b"),
        Regex("\\bsyllabus\\b"),
        Regex("\\bunits?\\b"),
        Regex("\\bmodules?\\b"),
        Regex("\\bchapters?\\b"),
        Regex("\\bdeadlines?\\b"),
        Regex("\\bdates?\\b"),
        Regex("\\bexam\\s+schedule\\b"),
        Regex("\\bweightage\\b"),
        Regex("\\brequirements?\\b"),
        Regex("\\bsummar(?:y|ize|ise|izing|ising)\\b"),
        Regex("\\bwhen\\b.*\\b(?:exam|test|deadline|due)\\b"),
    )

    fun evaluate(query: String): AcademicScopeDecision {
        val normalizedQuery = query.lowercase().replace('’', '\'').trim()
        if (explicitTutoringPatterns.any { it.containsMatchIn(normalizedQuery) }) {
            return blockedTutoring()
        }
        if (documentInspectionPatterns.any { it.containsMatchIn(normalizedQuery) }) {
            return AcademicScopeDecision.Allowed
        }
        if (Regex("\\bexplain\\b").containsMatchIn(normalizedQuery)) {
            return blockedTutoring()
        }
        return AcademicScopeDecision.Allowed
    }

    private fun blockedTutoring() = AcademicScopeDecision.BlockedTutoring(
        reason = "This request asks for tutoring or assignment-solving rather than document inspection.",
    )
}
