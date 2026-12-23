package tech.krvnium.campusbrain.domain.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PkceGenerator {
    private const val VERIFIER_BYTES = 64
    private val secureRandom = SecureRandom()

    fun generateVerifier(): String {
        val randomBytes = ByteArray(VERIFIER_BYTES)
        secureRandom.nextBytes(randomBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes)
    }

    fun challengeFor(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}
