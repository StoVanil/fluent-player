package io.github.zennmn.fluentplayer.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Port of Folia's `src/utils/lyrics/matchScore.ts` and `amllDbCandidates.ts`.
 */
data class AmllSearchQuery(
    val q: String? = null,
    val musicName: String? = null,
    val artistName: String? = null,
)

data class LyricMatchTarget(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
)

data class LyricMatchCandidateInfo(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
)

object LyricMatchScore {
    private const val WEIGHT_TITLE = 45.0
    private const val WEIGHT_ARTIST = 25.0
    private const val WEIGHT_ALBUM = 30.0
    private const val COMPONENT_MISS_CAP = 74.0
    const val AUTO_MATCH_MIN_SCORE = 75

    private val querySeparator = Regex("\\s+-\\s+")
    private val artistSeparator = Regex("\\s*[,，、&]\\s*|\\s+(?:feat\\.?|ft\\.?|featuring|与)\\s+", RegexOption.IGNORE_CASE)
    private val titleSuffixRegex = Regex("(?:\\s*[(\\[（【][^)\\]）】]*[)\\]）】])+\\s*$")
    private val featBracketRegex = Regex("[(\\[（【]\\s*(?:feat|featuring|ft)\\.?\\s+[^)\\]）】]+[)\\]）】]", RegexOption.IGNORE_CASE)
    private val featTailRegex = Regex("\\b(?:feat|featuring|ft)\\.?\\s+.+$", RegexOption.IGNORE_CASE)
    private val bracketGroupRegex = Regex("[(\\[（【]([^)\\]）】]+)[)\\]）】]")
    private val versionMarkerRegex = Regex(
        "(instrumental|inst|off\\s*vocal|karaoke|remix|mix|version|ver\\.?|cover|live|edit|arrange|伴奏|カラオケ|インスト|リミックス|remaster|remastered)",
        RegexOption.IGNORE_CASE,
    )
    private val punctSymbolRegex = Regex("[\\p{P}\\p{S}]")
    private val multiSpaceRegex = Regex("\\s+")

    // Compact high-frequency Traditional -> Simplified folding for cross-script matching
    private val t2sMap = mapOf(
        '愛' to '爱', '戀' to '恋', '夢' to '梦', '風' to '风', '雲' to '云', '電' to '电',
        '聲' to '声', '聽' to '听', '說' to '说', '話' to '话', '語' to '语', '歌' to '歌',
        '樂' to '乐', '曲' to '曲', '時' to '时', '間' to '间', '長' to '长', '開' to '开',
        '關' to '关', '東' to '东', '華' to '华', '國' to '国', '學' to '学', '書' to '书',
        '寫' to '写', '畫' to '画', '點' to '点', '線' to '线', '面' to '面', '體' to '体',
        '無' to '无', '與' to '与', '為' to '为', '這' to '这', '個' to '个', '們' to '们',
        '來' to '来', '過' to '过', '還' to '还', '會' to '会', '對' to '对', '飛' to '飞',
        '車' to '车', '門' to '门', '鳥' to '鸟', '魚' to '鱼', '龍' to '龙', '島' to '岛',
        '陽' to '阳', '陰' to '阴', '廣' to '广', '場' to '场', '機' to '机', '動' to '动',
        '發' to '发', '頭' to '头', '淚' to '泪', '痛' to '痛', '離' to '离', '傷' to '伤',
        '憶' to '忆', '溫' to '温', '柔' to '柔', '紅' to '红', '藍' to '蓝', '綠' to '绿',
        '黃' to '黄', '黒' to '黑', '白' to '白', '夜' to '夜', '星' to '星', '輕' to '轻',
        '親' to '亲', '見' to '见', '忘' to '忘', '記' to '记', '誰' to '谁', '讓' to '让',
        '經' to '经', '總' to '总', '結' to '结', '實' to '实', '現' to '现', '變' to '变',
        '裏' to '里', '邊' to '边', '遠' to '远', '後' to '后', '妳' to '你', '她' to '她',
        '撫' to '抚', '誘' to '诱', '発' to '发', '撃' to '击', '擊' to '击', '離' to '离',
        '関' to '关', '優' to '优', '儚' to '梦', '桜' to '樱', '涙' to '泪', '恋' to '恋',
        '伝' to '传', '駅' to '站', '薬' to '药', '気' to '气', '楽' to '乐', '読' to '读',
        '説' to '说', '聴' to '听', '絵' to '绘', '続' to '续', '終' to '终', '輝' to '辉',
    )

    fun buildAmllSearchQueries(query: String): List<AmllSearchQuery> {
        val parts = query.split(querySeparator).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        if (parts.size == 1) {
            return listOf(AmllSearchQuery(musicName = parts[0]), AmllSearchQuery(q = parts[0]))
        }
        val musicName = parts[0]
        val artistPart = parts[1]
        val baseName = musicName.replace(titleSuffixRegex, "").trim().ifEmpty { musicName }
        val firstArtist = artistPart.split(artistSeparator).firstOrNull()?.trim().orEmpty()

        val result = ArrayList<AmllSearchQuery>()
        if (firstArtist.isNotEmpty()) result += AmllSearchQuery(musicName = musicName, artistName = firstArtist)
        if (firstArtist.isNotEmpty() && baseName != musicName) {
            result += AmllSearchQuery(musicName = baseName, artistName = firstArtist)
        }
        result += AmllSearchQuery(musicName = baseName)
        return result
    }

    fun normalizeMatchText(value: String): String {
        val folded = buildString(value.length) {
            for (ch in value) append(t2sMap[ch] ?: ch)
        }
        return folded
            .lowercase()
            .replace(punctSymbolRegex, "")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun normalizeTitleForMatch(value: String): String {
        val cleaned = value
            .replace(featBracketRegex, "")
            .replace(featTailRegex, "")
            .replace(bracketGroupRegex) { m ->
                if (versionMarkerRegex.containsMatchIn(m.groupValues[1])) m.value else ""
            }
        return normalizeMatchText(cleaned)
    }

    private fun stringSimilarity(
        s1: String,
        s2: String,
        normalizer: (String) -> String = ::normalizeMatchText,
    ): Double {
        val n1 = normalizer(s1)
        val n2 = normalizer(s2)
        if (n1.isEmpty() || n2.isEmpty()) return 0.0
        if (n1 == n2) return 1.0
        if (n1.contains(n2) || n2.contains(n1)) {
            return min(n1.length, n2.length).toDouble() / max(n1.length, n2.length).toDouble()
        }
        val set1 = n1.toSet()
        val set2 = n2.toSet()
        val inter = set1.count { it in set2 }
        val union = (set1 + set2).size
        return if (union > 0) inter.toDouble() / union.toDouble() else 0.0
    }

    private fun artistSimilarity(target: String, candidate: String): Double {
        val tList = target.split(Regex("[,&、/]|feat\\.?|ft\\.?|featuring|与", RegexOption.IGNORE_CASE))
            .map(::normalizeMatchText).filter { it.isNotEmpty() }
        val cList = candidate.split(Regex("[,&、/]|feat\\.?|ft\\.?|featuring|与", RegexOption.IGNORE_CASE))
            .map(::normalizeMatchText).filter { it.isNotEmpty() }
        if (tList.isEmpty() || cList.isEmpty()) return stringSimilarity(target, candidate)

        var matches = 0
        for (a1 in tList) {
            if (cList.any { a2 -> a1 == a2 || (a1.length >= 3 && a2.contains(a1)) || (a2.length >= 3 && a1.contains(a2)) }) {
                matches++
            }
        }
        val tokenSim = matches.toDouble() / max(tList.size, cList.size).toDouble()
        val mainHit = (tList[0] == cList[0]) ||
            (tList[0].length >= 3 && cList[0].contains(tList[0])) ||
            (cList[0].length >= 3 && tList[0].contains(cList[0]))
        val mainBonus = if (mainHit) max(tokenSim, 0.7) else tokenSim
        return max(mainBonus, stringSimilarity(target, candidate))
    }

    private fun durationMultiplier(targetMs: Long, candidateMs: Long): Double {
        if (targetMs <= 0L || candidateMs <= 0L) return 0.9
        val diff = abs(targetMs - candidateMs)
        return when {
            diff <= 1_000L -> 1.0
            diff <= 3_000L -> 0.95
            diff <= 5_000L -> 0.75
            diff <= 10_000L -> 0.35
            else -> 0.1
        }
    }

    fun calculateScore(target: LyricMatchTarget, candidate: LyricMatchCandidateInfo): Int {
        val titleSim = stringSimilarity(target.title, candidate.title, ::normalizeTitleForMatch)
        val titleScore = titleSim * WEIGHT_TITLE

        val artistSim = if (target.artist.isNotBlank()) artistSimilarity(target.artist, candidate.artist) else 1.0
        val artistScore = artistSim * WEIGHT_ARTIST

        val hasTargetAlbum = target.album.isNotBlank() && !target.album.equals("Unknown Album", true)
        val hasCandAlbum = candidate.album.isNotBlank() && !candidate.album.equals("Unknown Album", true)
        val albumSim: Double? = if (hasTargetAlbum && hasCandAlbum) {
            stringSimilarity(target.album, candidate.album, ::normalizeTitleForMatch)
        } else null
        val albumScore = when {
            albumSim != null -> albumSim * WEIGHT_ALBUM
            hasTargetAlbum -> 0.0
            else -> WEIGHT_ALBUM
        }

        val identity = titleScore + artistScore + albumScore
        val titleMatched = titleSim >= 0.65
        val artistMatched = target.artist.isBlank() || artistSim >= 0.5
        val albumMatched = albumSim != null && albumSim >= 0.65
        val reliable = titleMatched && (artistMatched || albumMatched)
        val capped = if (reliable) identity else min(identity, COMPONENT_MISS_CAP)

        val total = capped * durationMultiplier(target.durationMs, candidate.durationMs)
        return total.roundToInt().coerceIn(0, 100)
    }
}
