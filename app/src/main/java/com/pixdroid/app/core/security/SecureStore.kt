package com.pixdroid.app.core.security

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android Keystore-backed storage for the VModel API token and the optional app PIN.
 *
 * The token is encrypted with a non-exportable AES-256-GCM key held by the Keystore.
 * Only the ciphertext is written to private SharedPreferences. The token is never
 * logged, included in diagnostics, or copied into ordinary preference backups.
 */
class SecureStore(context: Context) {

    private val prefs = context.getSharedPreferences("pixdroid_secure", Context.MODE_PRIVATE)
    private val alias = "pixdroid_master_key_v1"

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun getOrCreateKey(): SecretKey {
        val ks = keyStore()
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + "." + Base64.encodeToString(body, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String? = runCatching {
        val (ivPart, bodyPart) = payload.split(".", limit = 2)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, Base64.decode(ivPart, Base64.NO_WRAP))
        )
        String(cipher.doFinal(Base64.decode(bodyPart, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrNull()

    fun saveApiKey(key: String) {
        val trimmed = key.trim()
        require(trimmed.isNotBlank()) { "API key cannot be empty" }
        prefs.edit().putString("api_key_cipher", encrypt(trimmed)).apply()
    }

    fun apiKey(): String? = prefs.getString("api_key_cipher", null)?.let(::decrypt)?.takeIf { it.isNotBlank() }

    fun hasApiKey(): Boolean = apiKey() != null

    fun clearApiKey() {
        prefs.edit().remove("api_key_cipher").apply()
    }

    fun maskedApiKey(): String {
        val key = apiKey() ?: return "Not configured"
        if (key.length <= 8) return "*".repeat(key.length)
        return key.take(4) + "�".repeat((key.length - 8).coerceAtMost(28)) + key.takeLast(4)
    }

    // ---- PIN protection -----------------------------------------------------

    fun setPin(pin: String) {
        if (pin.isBlank()) {
            prefs.edit().remove("pin_salt").remove("pin_hash").apply()
            return
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun hasPin(): Boolean = prefs.getString("pin_hash", null) != null

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString("pin_salt", null) ?: return false
        val expected = prefs.getString("pin_hash", null) ?: return false
        val actual = Base64.encodeToString(
            hashPin(pin, Base64.decode(salt, Base64.NO_WRAP)),
            Base64.NO_WRAP
        )
        return MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())
    }

    fun clearPin() {
        prefs.edit().remove("pin_salt").remove("pin_hash").apply()
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // ---- Developer tools ----------------------------------------------------

    @Volatile
    private var developerUnlockedAt: Long = 0L

    fun unlockDeveloperSession() {
        developerUnlockedAt = System.currentTimeMillis()
    }

    fun isDeveloperSessionValid(): Boolean =
        developerUnlockedAt > 0 && System.currentTimeMillis() - developerUnlockedAt < 10 * 60 * 1000

    fun lockDeveloperSession() {
        developerUnlockedAt = 0
    }

    companion object {
        fun redact(value: String?): String {
            if (value.isNullOrBlank()) return "*"
            if (value.length <= 6) return "***"
            return value.take(2) + "���" + value.takeLast(2)
        }
    }
}
