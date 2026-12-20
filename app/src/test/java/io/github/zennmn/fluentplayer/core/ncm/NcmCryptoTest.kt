package io.github.zennmn.fluentplayer.core.ncm

import io.github.zennmn.fluentplayer.core.OnlineLyricSource
import io.github.zennmn.fluentplayer.core.runCatchingCancellable
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NcmCryptoTest {
    @Test
    fun weapi_producesParamsAnd256HexEncSecKey() {
        val result = NcmCrypto.weapi("""{"id":12345}""")
        assertTrue(result["params"].orEmpty().isNotEmpty())
        assertEquals(256, result["encSecKey"]?.length)
        assertTrue(result["encSecKey"].orEmpty().all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun eapi_encryptDecryptRoundTrip() {
        val uri = "/api/song/detail"
        val json = """{"id":123}"""
        val enc = NcmCrypto.eapi(uri, json)
        val params = enc["params"]
        assertNotNull(params)
        val decrypted = NcmCrypto.eapiReqDecrypt(params!!)
        assertNotNull(decrypted)
        assertEquals(uri, decrypted!!.first)
        assertEquals(json, decrypted.second)
    }

    @Test
    fun linuxapi_producesUpperHexEparams() {
        val enc = NcmCrypto.linuxapi("""{"method":"POST","url":"https://music.163.com/api/test"}""")
        val eparams = enc["eparams"].orEmpty()
        assertTrue(eparams.isNotEmpty())
        assertTrue(eparams.all { it in '0'..'9' || it in 'A'..'F' })
    }

    @Test
    fun anonymousUsername_andDeviceIdFormat() {
        val deviceId = NcmCrypto.generateDeviceId()
        assertEquals(52, deviceId.length)
        assertTrue(deviceId.all { it in '0'..'9' || it in 'A'..'F' })
        val encoded = NcmCrypto.encodeAnonymousUsername(deviceId)
        assertTrue(encoded.isNotBlank())
    }

    @Test
    fun normalizeAudioUrl_preservesOriginalHttpScheme() {
        val orig = "  http://m802.music.126.net/test.mp3?vuutv=abc  "
        assertEquals("http://m802.music.126.net/test.mp3?vuutv=abc", NcmClient.normalizeAudioUrl(orig))
    }

    @Test
    fun onlineLyricSource_containsNetease() {
        assertTrue(OnlineLyricSource.entries.contains(OnlineLyricSource.NETEASE))
    }

    @Test
    fun selectNcmCookieForRequest_routingMatrix() {
        val primary = "MUSIC_U=primary_user"
        val vip = "MUSIC_U=vip_donor"

        // Incognito always strips cookies regardless of shared VIP or request type
        assertNull(selectNcmCookieForRequest(true, incognitoMode = true, sharedVipMode = true, primary, vip))
        assertNull(selectNcmCookieForRequest(false, incognitoMode = true, sharedVipMode = false, primary, vip))

        // Shared VIP routes ONLY audio URL requests to VIP cookie
        assertEquals(vip, selectNcmCookieForRequest(true, incognitoMode = false, sharedVipMode = true, primary, vip))
        assertEquals(primary, selectNcmCookieForRequest(false, incognitoMode = false, sharedVipMode = true, primary, vip))

        // Local account (blank primary) + Shared VIP: audio uses VIP, browse/search stays anonymous
        assertEquals(vip, selectNcmCookieForRequest(true, incognitoMode = false, sharedVipMode = true, "", vip))
        assertNull(selectNcmCookieForRequest(false, incognitoMode = false, sharedVipMode = true, "", vip))

        // Shared VIP enabled without VIP cookie falls back to primary
        assertEquals(primary, selectNcmCookieForRequest(true, incognitoMode = false, sharedVipMode = true, primary, ""))

        // Shared VIP disabled keeps all requests on primary
        assertEquals(primary, selectNcmCookieForRequest(true, incognitoMode = false, sharedVipMode = false, primary, vip))
        assertEquals(primary, selectNcmCookieForRequest(false, incognitoMode = false, sharedVipMode = false, primary, vip))
    }

    @Test(expected = CancellationException::class)
    fun runCatchingCancellable_rethrowsCancellation() {
        runCatchingCancellable<Unit> {
            throw CancellationException("StandaloneCoroutine was cancelled")
        }
    }

    @Test
    fun runCatchingCancellable_capturesRegularFailure() {
        val result = runCatchingCancellable<String> {
            throw IllegalStateException("network down")
        }
        assertTrue(result.isFailure)
        assertEquals("network down", result.exceptionOrNull()?.message)
    }

    @Test
    fun resolveFavoriteStorageTarget_routesThreeModes() {
        assertEquals(
            FavoriteStorageTarget.ACCOUNT_CLOUD,
            resolveFavoriteStorageTarget(incognitoMode = false, hasPrimaryAccount = true),
        )
        assertEquals(
            FavoriteStorageTarget.LOCAL_STORE,
            resolveFavoriteStorageTarget(incognitoMode = false, hasPrimaryAccount = false),
        )
        assertEquals(
            FavoriteStorageTarget.INCOGNITO_MEMORY,
            resolveFavoriteStorageTarget(incognitoMode = true, hasPrimaryAccount = true),
        )
        assertEquals(
            FavoriteStorageTarget.INCOGNITO_MEMORY,
            resolveFavoriteStorageTarget(incognitoMode = true, hasPrimaryAccount = false),
        )
    }
}
