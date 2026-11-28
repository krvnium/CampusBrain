package tech.krvnium.campusbrain.domain.documents

object FtsQuerySanitizer {
    private val tokenPattern = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*")

    fun sanitize(query: String): String? {
        val terms = tokenPattern.findAll(query).map { it.value }.toList()
        if (terms.isEmpty()) return null
        return terms.joinToString(separator = " AND ") { term -> "\"$term\"" }
    }
}
