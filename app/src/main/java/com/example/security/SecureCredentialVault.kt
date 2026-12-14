package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.net.InetAddress
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM credential vault using AndroidKeyStore.
 * Stores scoped API/OAuth/Bridge tokens encrypted on-device; never stores plain-text master passwords.
 */
class SecureCredentialVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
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

    fun saveSecret(userId: String, key: String, secretValue: String) {
        if (userId.isBlank() || secretValue.isBlank()) return
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(secretValue.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + cipherBytes.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit().putString("${userId}_$key", encoded).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt credential", e)
            throw IllegalStateException("Secure credential encryption failed", e)
        }
    }

    fun readSecret(userId: String, key: String): String? {
        if (userId.isBlank()) return null
        val encoded = prefs.getString("${userId}_$key", null) ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt credential", e)
            null
        }
    }

    fun clearUserSecrets(userId: String) {
        if (userId.isBlank()) return
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("${userId}_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    companion object {
        private const val TAG = "SecureCredentialVault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "bilal_ai_trader_broker_aes_key"
        private const val PREFS_NAME = "bilal_secure_broker_vault"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val KEY_BROKER_TOKEN = "broker_token"
        const val KEY_BROKER_ACCOUNT_ID = "broker_account_id"
        const val KEY_BRIDGE_URL = "bridge_url"

        fun maskAccountId(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.length <= 4) return "••••$trimmed"
            return "••••${trimmed.takeLast(4)}"
        }

        /**
         * Validates that a custom MT5/broker bridge endpoint is strict HTTPS and blocks loopback,
         * link-local, or private network addresses to protect against SSRF.
         */
        fun validateSecureBridgeUrl(url: String): Result<URI> {
            return try {
                val uri = URI(url.trim())
                if (!uri.scheme.equals("https", ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("Only encrypted HTTPS endpoints are permitted."))
                }
                val host = uri.host?.lowercase()
                    ?: return Result.failure(IllegalArgumentException("Invalid endpoint hostname."))
                if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "169.254.169.254") {
                    return Result.failure(IllegalArgumentException("Localhost and metadata addresses are blocked for security."))
                }
                val resolved = InetAddress.getAllByName(host)
                if (resolved.any { it.isLoopbackAddress || it.isLinkLocalAddress || it.isSiteLocalAddress || it.isAnyLocalAddress }) {
                    return Result.failure(IllegalArgumentException("Private or internal network endpoints are not allowed."))
                }
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Malformed HTTPS bridge URL: ${e.message}"))
            }
        }
    }
}
