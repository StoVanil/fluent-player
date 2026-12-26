package io.github.zennmn.fluentplayer.core.ncm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class SecureCookieAndServerTest {

    private fun testAesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun aesGcmCipher_roundTripsAndUsesRandomIv() {
        val key = testAesKey()
        val secret = "MUSIC_U=abcdef1234567890; os=pc; __csrf=xyz"
        val enc1 = AesGcmCookieCipher.encrypt(secret, key)
        val enc2 = AesGcmCookieCipher.encrypt(secret, key)
        assertTrue(AesGcmCookieCipher.isEncrypted(enc1))
        assertNotEquals(enc1, enc2)
        assertFalse(enc1.contains("MUSIC_U"))
        assertEquals(secret, AesGcmCookieCipher.decrypt(enc1, key))
        assertEquals(secret, AesGcmCookieCipher.decrypt(enc2, key))
    }

    @Test(expected = Exception::class)
    fun aesGcmCipher_rejectsTamperedCiphertext() {
        val key = testAesKey()
        val enc = AesGcmCookieCipher.encrypt("MUSIC_U=secret_token", key)
        val lastChar = enc.last()
        val flipped = if (lastChar == 'A') 'B' else 'A'
        val tampered = enc.dropLast(1) + flipped
        AesGcmCookieCipher.decrypt(tampered, key)
    }

    @Test
    fun validateExternalServerUrl_enforcesHttpsAndLanOptIn() {
        assertTrue(validateExternalServerUrl("http://ncm.example.com", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("http://192.168.1.10:3000", trustLan = true).isFailure)
        assertTrue(validateExternalServerUrl("https://user:pass@ncm.example.com", trustLan = true).isFailure)
        assertTrue(validateExternalServerUrl("https://192.168.1.10:3000", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("https://127.0.0.1:3000", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("https://localhost:3000", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("https://10.0.0.8", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("https://172.16.5.2", trustLan = false).isFailure)
        assertTrue(validateExternalServerUrl("https://my-nas.local:8443", trustLan = false).isFailure)

        assertEquals(
            "https://192.168.1.10:3000",
            validateExternalServerUrl("https://192.168.1.10:3000/", trustLan = true).getOrNull(),
        )
        assertEquals(
            "https://ncm.example.com",
            validateExternalServerUrl("https://ncm.example.com/", trustLan = false).getOrNull(),
        )
        assertTrue(
            validateExternalServerUrl(
                "https://evil.example.com",
                trustLan = false,
                allowedHosts = setOf("ncm.example.com"),
            ).isFailure,
        )
        assertTrue(
            validateExternalServerUrl(
                "https://ncm.example.com",
                trustLan = false,
                allowedHosts = setOf("ncm.example.com"),
            ).isSuccess,
        )
    }

    @Test
    fun normalizeAudioUrl_upgradesNeteaseHttpToHttps() {
        assertEquals(
            "https://m801.music.126.net/2026/track.mp3?vuutv=abc",
            NcmClient.normalizeAudioUrl("http://m801.music.126.net/2026/track.mp3?vuutv=abc"),
        )
        assertEquals(
            "https://music.163.com/song/media/outer/url?id=123",
            NcmClient.normalizeAudioUrl("http://music.163.com/song/media/outer/url?id=123"),
        )
        assertEquals(
            "http://other.example.com/a.mp3",
            NcmClient.normalizeAudioUrl("http://other.example.com/a.mp3"),
        )
    }
}
