package io.github.zennmn.fluentplayer.core.ncm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NcmExtendedParsersTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun parsesAlbumArtistAndPlaylistSearchResults() {
        val albumJson = json.parseToJsonElement(
            """
            {"result":{"albums":[{"id":12,"name":"Test Album","size":10,"publishTime":1700000000000,"artist":{"id":9,"name":"Singer"}}]}}
            """.trimIndent(),
        ).jsonObject
        val albums = NcmExtendedParsers.parseAlbumSearch(albumJson)
        assertEquals(1, albums.size)
        assertEquals(12L, albums[0].id)
        assertEquals("Singer", albums[0].artistName)
        assertEquals(9L, albums[0].artistId)

        val artistJson = json.parseToJsonElement(
            """
            {"result":{"artists":[{"id":9,"name":"Singer","alias":["S"],"albumSize":5,"musicSize":40}]}}
            """.trimIndent(),
        ).jsonObject
        val artists = NcmExtendedParsers.parseArtistSearch(artistJson)
        assertEquals(1, artists.size)
        assertEquals("S", artists[0].alias)
        assertEquals(40, artists[0].musicSize)

        val plJson = json.parseToJsonElement(
            """
            {"result":{"playlists":[{"id":77,"name":"Mix","trackCount":25,"playCount":9999,"creator":{"nickname":"Owner"}}]}}
            """.trimIndent(),
        ).jsonObject
        val pls = NcmExtendedParsers.parsePlaylistSearch(plJson)
        assertEquals(1, pls.size)
        assertEquals("Owner", pls[0].creatorName)
        assertEquals(25, pls[0].trackCount)
    }

    @Test
    fun parsesCommentsAndWikiWithFallback() {
        val commentJson = json.parseToJsonElement(
            """
            {
              "total": 120,
              "more": true,
              "hotComments": [{"commentId": 1, "content": "好听", "timeStr": "2026-12-01", "likedCount": 88, "user": {"nickname": "A"}}],
              "comments": [{"commentId": 2, "content": "回复", "beReplied": [{"content": "原评", "user": {"nickname": "B"}}], "user": {"nickname": "C"}}]
            }
            """.trimIndent(),
        ).jsonObject
        val page = NcmExtendedParsers.parseCommentsPage(commentJson)
        assertEquals(120L, page.total)
        assertTrue(page.hasMore)
        assertEquals("好听", page.hotComments.first().content)
        assertEquals("B", page.comments.first().repliedUser)

        val song = NcmSong(id = 55L, name = "Song", artists = "Artist", album = "Album", durationMs = 200_000L)
        val fallbackWiki = NcmExtendedParsers.parseSongWiki(song, null)
        assertEquals(1, fallbackWiki.blocks.size)
        assertTrue(fallbackWiki.blocks.first().content.contains("Song"))

        val wikiJson = json.parseToJsonElement(
            """
            {"data":{"blocks":[{"uiElement":{"mainTitle":{"title":"音乐百科"}},"creatives":[{"uiElement":{"mainTitle":{"title":"曲风"},"textLinks":[{"text":"J-Pop"}]}}]}]}}
            """.trimIndent(),
        ).jsonObject
        val structured = NcmExtendedParsers.parseSongWiki(song, wikiJson)
        assertEquals(listOf("J-Pop"), structured.genres)
    }
}
