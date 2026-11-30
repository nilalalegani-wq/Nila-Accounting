package com.example.core.common

import java.security.SecureRandom

/**
 * Privacy-preserving logger with automatic financial/SMS PII redaction (§11.2, §19.10, §21.3)
 * and time-ordered UUIDv7 generator for Sync-friendly IDs (§5).
 */
object SafeLogger {
    private val digitsRegex = Regex("""\d{4,}""")

    fun redact(message: String): String {
        return digitsRegex.replace(message) { match ->
            val v = match.value
            if (v.length <= 4) "****" else "***${v.takeLast(2)}"
        }
    }

    fun info(tag: String, message: String) {
        // Redacts any 4+ digit sequence so raw account numbers, OTPs, or amounts never leak into logs
        val safeMsg = redact(message)
        println("[$tag] $safeMsg")
    }
}

object UuidV7 {
    private val random = SecureRandom()

    fun generate(timestampMs: Long = System.currentTimeMillis()): String {
        val value = ByteArray(16)
        random.nextBytes(value)

        // 48-bit big-endian timestamp
        value[0] = ((timestampMs shr 40) and 0xFF).toByte()
        value[1] = ((timestampMs shr 32) and 0xFF).toByte()
        value[2] = ((timestampMs shr 24) and 0xFF).toByte()
        value[3] = ((timestampMs shr 16) and 0xFF).toByte()
        value[4] = ((timestampMs shr 8) and 0xFF).toByte()
        value[5] = (timestampMs and 0xFF).toByte()

        // version 7 (0111)
        value[6] = ((value[6].toInt() and 0x0F) or 0x70).toByte()
        // variant 2 (10xx)
        value[8] = ((value[8].toInt() and 0x3F) or 0x80).toByte()

        val sb = StringBuilder(36)
        for (i in 0 until 16) {
            if (i == 4 || i == 6 || i == 8 || i == 10) sb.append('-')
            sb.append("%02x".format(value[i]))
        }
        return sb.toString()
    }
}
