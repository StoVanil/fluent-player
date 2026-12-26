package io.github.zennmn.fluentplayer.core

import java.net.URI

sealed class NeteaseDeepLink {
    data class Song(val id: Long) : NeteaseDeepLink()
    data class Playlist(val id: Long) : NeteaseDeepLink()
    data class Album(val id: Long) : NeteaseDeepLink()
    data class Artist(val id: Long) : NeteaseDeepLink()
}

/**
 * Parses `music.163.com` and `y.music.163.com` links including desktop hash routes (`/#/song?id=...`)
 * and mobile paths (`/m/playlist?id=...`).
 */
fun parseNeteaseDeepLink(rawUrl: String?): NeteaseDeepLink? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host != "music.163.com" && host != "y.music.163.com") return null

    // Prefer fragment route (e.g. "/#/song?id=123") when present, else path+query
    val routeAndQuery = uri.fragment?.takeIf { it.contains('?') || it.startsWith('/') }
        ?: buildString {
            append(uri.path.orEmpty())
            if (!uri.rawQuery.isNullOrBlank()) {
                append('?')
                append(uri.rawQuery)
            }
        }

    val routePart = routeAndQuery.substringBefore('?')
        .trim()
        .removePrefix("/")
        .removePrefix("m/")
        .trimEnd('/')
        .lowercase()
    val queryPart = routeAndQuery.substringAfter('?', "")
    val params = queryPart.split('&').mapNotNull { pair ->
        val eq = pair.indexOf('=')
        if (eq <= 0) null
        else pair.substring(0, eq).lowercase() to pair.substring(eq + 1)
    }.toMap()

    val id = params["id"]?.takeWhile { it.isDigit() }?.toLongOrNull() ?: return null
    if (id <= 0L) return null

    return when (routePart) {
        "song" -> NeteaseDeepLink.Song(id)
        "playlist" -> NeteaseDeepLink.Playlist(id)
        "album" -> NeteaseDeepLink.Album(id)
        "artist" -> NeteaseDeepLink.Artist(id)
        else -> null
    }
}
