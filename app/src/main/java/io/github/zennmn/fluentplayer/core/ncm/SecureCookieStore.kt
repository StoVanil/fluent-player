package io.github.zennmn.fluentplayer.core.ncm

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pure JVM AES-256/GCM helper for encrypting sensitive NetEase session values
 * (`MUSIC_U`, `MUSIC_A`, VIP cookie) at rest.
 *
 * Wire format: `enc:v1:<Base64(12-byte IV || ciphertext || 16-byte GCM tag)>`.
 */
object AesGcmCookieCipher {
    const val PREFIX = "enc:v1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH_BYTES = 12
    private const val TAG_LENGTH_BITS = 128

    fun isEncrypted(value: String): Boolean = value.startsWith(PREFIX)

    fun encrypt(plainText: String, key: SecretKey, random: SecureRandom = SecureRandom()): String {
        if (plainText.isEmpty()) return ""
        val iv = ByteArray(IV_LENGTH_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return PREFIX + Base64.getEncoder().encodeToString(combined)
    }

    fun decrypt(stored: String, key: SecretKey): String {
        if (stored.isEmpty()) return ""
        if (!isEncrypted(stored)) return stored
        val payload = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
        if (payload.size <= IV_LENGTH_BYTES) {
            throw IllegalArgumentException("Encrypted cookie payload too short")
        }
        val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
        val cipherBytes = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }
}

/**
 * Android Keystore backed wrapper around `MODE_PRIVATE` SharedPreferences.
 * Automatically migrates legacy plaintext keys (`cookie`, `vip_audio_cookie`, `anonymous_token`)
 * into AES/GCM ciphertext (`*_enc`) and deletes the plaintext entries.
 */
class SecureCookieStore(
    private val prefs: SharedPreferences,
    private val keyProvider: () -> SecretKey = { getOrCreateAndroidKeystoreKey() },
) {
    constructor(context: Context, prefs: SharedPreferences) : this(
        prefs = prefs,
        keyProvider = { getOrCreateAndroidKeystoreKey() },
    )

    companion object {
        private const val KEY_ALIAS = "fluent_ncm_cookie_aes_gcm_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        const val LEGACY_COOKIE_KEY = "cookie"
        const val LEGACY_VIP_COOKIE_KEY = "vip_audio_cookie"
        const val LEGACY_ANON_TOKEN_KEY = "anonymous_token"

        const val ENC_COOKIE_KEY = "cookie_enc"
        const val ENC_VIP_COOKIE_KEY = "vip_audio_cookie_enc"
        const val ENC_ANON_TOKEN_KEY = "anonymous_token_enc"

        private fun getOrCreateAndroidKeystoreKey(): SecretKey {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGen.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            return keyGen.generateKey()
        }
    }

    init {
        migrateLegacyPlaintextIfNeeded()
    }

    private fun migrateLegacyPlaintextIfNeeded() {
        val pairs = listOf(
            LEGACY_COOKIE_KEY to ENC_COOKIE_KEY,
            LEGACY_VIP_COOKIE_KEY to ENC_VIP_COOKIE_KEY,
            LEGACY_ANON_TOKEN_KEY to ENC_ANON_TOKEN_KEY,
        )
        val pending = pairs.filter { (legacy, _) -> prefs.contains(legacy) }
        if (pending.isEmpty()) return

        val key = runCatching { keyProvider() }.getOrNull() ?: return
        val editor = prefs.edit()
        for ((legacy, encKey) in pending) {
            val plain = prefs.getString(legacy, "").orEmpty()
            if (plain.isNotEmpty() && prefs.getString(encKey, "").isNullOrEmpty()) {
                runCatching { AesGcmCookieCipher.encrypt(plain, key) }
                    .onSuccess { editor.putString(encKey, it) }
            }
            editor.remove(legacy)
        }
        editor.apply()
    }

    fun getSecret(encKey: String, legacyKey: String): String {
        val encValue = prefs.getString(encKey, "").orEmpty()
        if (encValue.isNotEmpty()) {
            val key = runCatching { keyProvider() }.getOrNull() ?: return ""
            return runCatching { AesGcmCookieCipher.decrypt(encValue, key) }.getOrDefault("")
        }
        val legacyValue = prefs.getString(legacyKey, "").orEmpty()
        if (legacyValue.isNotEmpty()) {
            setSecret(encKey, legacyKey, legacyValue)
        }
        return legacyValue
    }

    fun setSecret(encKey: String, legacyKey: String, value: String) {
        val editor = prefs.edit().remove(legacyKey)
        if (value.isEmpty()) {
            editor.remove(encKey).apply()
            return
        }
        val key = keyProvider()
        val encrypted = AesGcmCookieCipher.encrypt(value, key)
        editor.putString(encKey, encrypted).apply()
    }
}
