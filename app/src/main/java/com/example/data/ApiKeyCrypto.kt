package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom

object ApiKeyCrypto {
    private const val PREFIX = "xm1_live_"
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val secureRandom = SecureRandom()

    fun generateKey(): GeneratedApiKey {
        val secretPart = buildString(32) {
            repeat(32) {
                append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
            }
        }
        val plaintext = PREFIX + secretPart
        val masked = "$PREFIX${secretPart.take(4)}••••${secretPart.takeLast(4)}"
        val hash = sha256Hex(plaintext)
        return GeneratedApiKey(
            plaintextKey = plaintext,
            keyPrefix = masked,
            keyHash = hash
        )
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(bytes.size * 2) {
            for (b in bytes) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }
}
