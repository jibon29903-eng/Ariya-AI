package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android KeyStore AES-256-GCM encryption helper for local sensitive flags
 * and security audit verification, plus sensitive-data detection for Memory privacy protection.
 */
object SensitiveDataFilter {
    private val secretPatterns = listOf(
        Regex("AIza[0-9A-Za-z\\-_]{20,}"),
        Regex("sk-[0-9A-Za-z\\-_]{20,}"),
        Regex("ghp_[0-9A-Za-z]{20,}"),
        Regex("(?i)(password|passcode|pin|secret|api[_\\s-]?key|token|otp|cvv|private[_\\s-]?key)\\s*[:=]\\s*\\S+"),
        Regex("\\b(?:\\d[ -]*?){13,19}\\b")
    )

    fun containsSensitiveData(input: String): Boolean {
        return secretPatterns.any { it.containsMatchIn(input) }
    }

    fun getBlockedReason(input: String): String? {
        if (secretPatterns[0].containsMatchIn(input) ||
            secretPatterns[1].containsMatchIn(input) ||
            secretPatterns[2].containsMatchIn(input)
        ) {
            return "API keys or developer tokens cannot be saved to Memory for your security."
        }
        if (secretPatterns[3].containsMatchIn(input)) {
            return "Passwords, PINs, OTPs, or secrets are blocked from Memory storage."
        }
        if (secretPatterns[4].containsMatchIn(input)) {
            return "Card or sensitive financial account numbers are blocked from Memory storage."
        }
        return null
    }
}

class SecureVault(private val context: Context) {
    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "ariya_ai_local_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "ariya_secure_vault_prefs"
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun isKeystoreReady(): Boolean = runCatching {
        getOrCreateKey()
        true
    }.getOrDefault(false)

    fun putEncryptedString(key: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val payload = Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, payload)
            .apply()
    }

    fun getDecryptedString(key: String): String? {
        val payload = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key, null) ?: return null
        return runCatching {
            val bytes = Base64.decode(payload, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val ciphertext = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    fun setAppLockPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length < 4 || !clean.all { it.isDigit() }) return false
        val hash = sha256("ariya_pin_salt_v3:$clean")
        return runCatching {
            putEncryptedString(KEY_APP_LOCK_HASH, hash)
            true
        }.getOrElse {
            // Fallback to hashed preference if KeyStore is unavailable in test/emulator environment
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_APP_LOCK_FALLBACK_HASH, hash)
                .apply()
            true
        }
    }

    fun verifyAppLockPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.isEmpty()) return false
        val expectedHash = runCatching { getDecryptedString(KEY_APP_LOCK_HASH) }.getOrNull()
            ?: context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_APP_LOCK_FALLBACK_HASH, null)
            ?: return false
        val candidateHash = sha256("ariya_pin_salt_v3:$clean")
        return candidateHash == expectedHash
    }

    fun hasAppLockPin(): Boolean {
        val encrypted = runCatching { getDecryptedString(KEY_APP_LOCK_HASH) }.getOrNull()
        val fallback = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_LOCK_FALLBACK_HASH, null)
        return !encrypted.isNullOrBlank() || !fallback.isNullOrBlank()
    }

    private fun sha256(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun setPorcupineAccessKey(accessKey: String): Boolean {
        val clean = accessKey.trim()
        if (clean.isEmpty()) return false
        return runCatching {
            putEncryptedString(KEY_PORCUPINE_ACCESS, clean)
            true
        }.getOrElse {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PORCUPINE_FALLBACK, clean)
                .apply()
            true
        }
    }

    fun hasPorcupineAccessKey(): Boolean {
        val encrypted = runCatching { getDecryptedString(KEY_PORCUPINE_ACCESS) }.getOrNull()
        val fallback = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PORCUPINE_FALLBACK, null)
        return !encrypted.isNullOrBlank() || !fallback.isNullOrBlank()
    }

    fun clearPorcupineAccessKey() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PORCUPINE_ACCESS)
            .remove(KEY_PORCUPINE_FALLBACK)
            .apply()
    }

    fun clearAll() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    private object VaultKeys {
        const val HASH = "app_lock_pin_hash"
    }
}

private const val KEY_APP_LOCK_HASH = "app_lock_pin_hash"
private const val KEY_APP_LOCK_FALLBACK_HASH = "app_lock_pin_hash_fallback"
private const val KEY_PORCUPINE_ACCESS = "porcupine_access_key_enc"
private const val KEY_PORCUPINE_FALLBACK = "porcupine_access_key_fallback"
