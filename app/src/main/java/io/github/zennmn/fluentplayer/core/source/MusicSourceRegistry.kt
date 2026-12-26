package io.github.zennmn.fluentplayer.core.source

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Ordered registry of active [MusicSource] implementations.
 * Supports capability inspection and automatic multi-source fallback with duration validation.
 */
class MusicSourceRegistry(
    initialSources: List<MusicSource> = emptyList(),
) {
    private val sources = CopyOnWriteArrayList<MusicSource>(initialSources)

    fun setSources(ordered: List<MusicSource>) {
        sources.clear()
        sources.addAll(ordered)
    }

    fun register(source: MusicSource) {
        sources.removeAll { it.id == source.id }
        sources.add(source)
    }

    fun listSources(): List<MusicSource> = sources.toList()

    fun getSource(sourceId: String): MusicSource? = sources.firstOrNull { it.id == sourceId }

    fun capabilitiesOf(sourceId: String): Set<SourceCapability> =
        getSource(sourceId)?.capabilities ?: emptySet()

    fun supports(sourceId: String, capability: SourceCapability): Boolean =
        capability in capabilitiesOf(sourceId)

    /**
     * Resolves a playable audio URL by iterating through sources supporting [SourceCapability.PLAYBACK_RESOLVE]
     * in configured user priority order, validating stream duration before accepting a result.
     */
    suspend fun resolvePlaybackWithFallback(
        track: SourceTrack,
        qualityLevel: String,
        expectedDurationMs: Long = track.durationMs,
        preferredOrderIds: List<String> = emptyList(),
    ): Result<ResolvedAudioStream> {
        val candidates = orderedPlaybackCandidates(preferredOrderIds)
        if (candidates.isEmpty()) {
            return Result.failure(IllegalStateException("没有可用的音源插件"))
        }

        val failures = ArrayList<String>()
        for (source in candidates) {
            val res = runCatching { source.resolvePlaybackUrl(track, qualityLevel) }
                .getOrElse { Result.failure(it) }
            if (res.isSuccess) {
                val stream = res.getOrThrow()
                if (stream.url.isNotBlank() && validateResolvedAudioDuration(stream.durationMs, expectedDurationMs)) {
                    return Result.success(stream)
                }
                val reason = if (stream.url.isBlank()) "空链接" else "时长异常(${stream.durationMs / 1000}s/${expectedDurationMs / 1000}s)"
                failures.add("${source.displayName}: $reason")
            } else {
                failures.add("${source.displayName}: ${res.exceptionOrNull()?.message ?: "解析失败"}")
            }
        }
        return Result.failure(
            IllegalStateException("全部音源解析失败（${failures.joinToString("；")}）"),
        )
    }

    private fun orderedPlaybackCandidates(preferredOrderIds: List<String>): List<MusicSource> {
        val capable = sources.filter { it.supports(SourceCapability.PLAYBACK_RESOLVE) }
        if (preferredOrderIds.isEmpty()) return capable
        val byId = capable.associateBy { it.id }
        val ordered = ArrayList<MusicSource>(capable.size)
        for (id in preferredOrderIds) {
            byId[id]?.let { ordered.add(it) }
        }
        for (src in capable) {
            if (ordered.none { it.id == src.id }) ordered.add(src)
        }
        return ordered
    }
}
