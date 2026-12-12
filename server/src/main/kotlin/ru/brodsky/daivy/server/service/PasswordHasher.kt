package ru.brodsky.daivy.server.service

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Хэширование паролей алгоритмом PBKDF2 (HMAC-SHA256) с солью.
 * В базе хранится только хэш и соль, сам пароль восстановить нельзя.
 */
class PasswordHasher(private val iterations: Int = 60_000) {
    private val random = SecureRandom()

    fun newSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(value: String, salt: String): String {
        val spec = PBEKeySpec(value.toCharArray(), Base64.getDecoder().decode(salt), iterations, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun verify(value: String, salt: String, expectedHash: String): Boolean = hash(value, salt) == expectedHash

    /** Случайный токен сессии (выдаётся после входа). */
    fun newToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
