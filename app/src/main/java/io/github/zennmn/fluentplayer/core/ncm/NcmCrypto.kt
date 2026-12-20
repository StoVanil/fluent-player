package io.github.zennmn.fluentplayer.core.ncm

import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 1:1 Kotlin port of `SPlayer-Dev/ncm-api-rs/src/crypto.rs`, `src/util/device.rs`,
 * and `src/api/register_anonimous.rs` (WTFPL).
 */
object NcmCrypto {
    private val IV = "0102030405060708".toByteArray(StandardCharsets.UTF_8)
    private val PRESET_KEY = "0CoJUm6Qyw8W8jud".toByteArray(StandardCharsets.UTF_8)
    private val LINUXAPI_KEY = "rFgB&h#%2?^eDg:Q".toByteArray(StandardCharsets.UTF_8)
    private val EAPI_KEY = "e82ckenh8dichen8".toByteArray(StandardCharsets.UTF_8)
    private val ID_XOR_KEY_1 = "3go8&\$8*3*3h0k(2)2".toByteArray(StandardCharsets.UTF_8)
    private const val BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val HEX_UPPER = "0123456789ABCDEF"
    private const val HEX_LOWER = "0123456789abcdef"
    private const val LOWER_ALPHA = "abcdefghijklmnopqrstuvwxyz"

    private const val PUBLIC_KEY_DER_B64 =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDgtQn2JZ34ZC28NWYpAUd98iZ37BUrX/aKzmFbt7clFSs6sXqHauqKWqdtLkF2KexO40H1YTX8z2lSgBBOAxLsvaklV8k4cBFK9snQXE9/DDaFt6Rr7iVZMldczhC0JNgTz+SHXT6CBHuX3e9SdB1Ua44oncaTWz7OBGLbCiK45wIDAQAB"

    private val random = SecureRandom()

    private val rsaPublicKey: RSAPublicKey by lazy {
        val der = Base64.getDecoder().decode(PUBLIC_KEY_DER_B64)
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(der)) as RSAPublicKey
    }

    fun weapi(jsonText: String): Map<String, String> {
        val secretKey = buildString(16) {
            repeat(16) { append(BASE62[random.nextInt(BASE62.length)]) }
        }
        val firstEncrypt = aesCbcEncryptBase64(jsonText.toByteArray(StandardCharsets.UTF_8), PRESET_KEY, IV)
        val params = aesCbcEncryptBase64(firstEncrypt.toByteArray(StandardCharsets.UTF_8), secretKey.toByteArray(StandardCharsets.UTF_8), IV)
        val reversedKey = secretKey.reversed().toByteArray(StandardCharsets.UTF_8)
        val encSecKey = rsaEncryptNoPadding(reversedKey)
        return linkedMapOf(
            "params" to params,
            "encSecKey" to encSecKey,
        )
    }

    fun linuxapi(jsonText: String): Map<String, String> {
        return linkedMapOf(
            "eparams" to aesEcbEncryptHex(jsonText.toByteArray(StandardCharsets.UTF_8), LINUXAPI_KEY),
        )
    }

    fun eapi(uri: String, jsonText: String): Map<String, String> {
        val message = "nobody${uri}use${jsonText}md5forencrypt"
        val digest = md5HexLower(message.toByteArray(StandardCharsets.UTF_8))
        val data = "$uri-36cd479b6b5-$jsonText-36cd479b6b5-$digest"
        return linkedMapOf(
            "params" to aesEcbEncryptHex(data.toByteArray(StandardCharsets.UTF_8), EAPI_KEY),
        )
    }

    fun eapiReqDecrypt(encryptedHex: String): Pair<String, String>? {
        val decrypted = aesEcbDecryptHex(encryptedHex, EAPI_KEY) ?: return null
        val text = String(decrypted, StandardCharsets.UTF_8)
        val parts = text.split("-36cd479b6b5-", limit = 3)
        return if (parts.size >= 2) parts[0] to parts[1] else null
    }

    fun eapiResDecrypt(encryptedHex: String): String? {
        val decrypted = aesEcbDecryptHex(encryptedHex, EAPI_KEY) ?: return null
        return String(decrypted, StandardCharsets.UTF_8)
    }

    fun encodeAnonymousUsername(deviceId: String): String {
        val src = deviceId.toByteArray(StandardCharsets.UTF_8)
        val xored = ByteArray(src.size) { i ->
            (src[i].toInt() xor ID_XOR_KEY_1[i % ID_XOR_KEY_1.size].toInt()).toByte()
        }
        val md5 = MessageDigest.getInstance("MD5").digest(xored)
        val hashB64 = Base64.getEncoder().encodeToString(md5)
        val combined = "$deviceId $hashB64"
        return Base64.getEncoder().encodeToString(combined.toByteArray(StandardCharsets.UTF_8))
    }

    fun generateDeviceId(): String = buildString(52) {
        repeat(52) { append(HEX_UPPER[random.nextInt(16)]) }
    }

    fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return bytesToHexLower(bytes)
    }

    fun generateWnmcid(nowMs: Long = System.currentTimeMillis()): String {
        val prefix = buildString(6) {
            repeat(6) { append(LOWER_ALPHA[random.nextInt(LOWER_ALPHA.length)]) }
        }
        return "$prefix.$nowMs.01.0"
    }

    private fun aesCbcEncryptBase64(plaintext: ByteArray, key: ByteArray, iv: ByteArray): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return Base64.getEncoder().encodeToString(cipher.doFinal(plaintext))
    }

    private fun aesEcbEncryptHex(plaintext: ByteArray, key: ByteArray): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        return bytesToHexUpper(cipher.doFinal(plaintext))
    }

    private fun aesEcbDecryptHex(ciphertextHex: String, key: ByteArray): ByteArray? = runCatching {
        val cipherBytes = hexToBytes(ciphertextHex)
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        cipher.doFinal(cipherBytes)
    }.getOrNull()

    /**
     * Textbook RSA without padding: c = m^e mod n, left-padded to modulus byte length (128 bytes / 256 hex).
     */
    private fun rsaEncryptNoPadding(plaintext: ByteArray): String {
        val n = rsaPublicKey.modulus
        val e = rsaPublicKey.publicExponent
        val m = BigInteger(1, plaintext)
        val c = m.modPow(e, n)
        val nBytes = (n.bitLength() + 7) / 8
        val raw = c.toByteArray()
        val unsigned = if (raw.size > nBytes && raw[0] == 0.toByte()) {
            raw.copyOfRange(raw.size - nBytes, raw.size)
        } else raw
        val padded = ByteArray(nBytes)
        val copyOffset = (nBytes - unsigned.size).coerceAtLeast(0)
        unsigned.copyInto(padded, destinationOffset = copyOffset, startIndex = 0, endIndex = minOf(unsigned.size, nBytes))
        return bytesToHexLower(padded)
    }

    private fun md5HexLower(data: ByteArray): String =
        bytesToHexLower(MessageDigest.getInstance("MD5").digest(data))

    fun bytesToHexUpper(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            append(HEX_UPPER[v ushr 4])
            append(HEX_UPPER[v and 0x0F])
        }
    }

    fun bytesToHexLower(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            append(HEX_LOWER[v ushr 4])
            append(HEX_LOWER[v and 0x0F])
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        require(clean.length % 2 == 0) { "Odd hex length" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
