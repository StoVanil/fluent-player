package io.github.zennmn.fluentplayer.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.chrisbanes.haze.HazeState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.lyrickt.LyricBlendMode
import io.github.zennmn.lyrickt.LyricTypography
import io.github.zennmn.lyrickt.NativeLyricsView

@Composable
fun LyricsSurface(
    viewModel: PlayerViewModel,
    hasLyrics: Boolean,
    lyricVersion: Int,
    preparedSong: NativeLyricsView.PreparedSong?,
    protectedPhrases: Set<String>,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    distanceBlur: Boolean,
    lightweightMode: Boolean,
    topInsetPx: Int,
    bottomObstructionPx: Float,
    topObstructionPx: Float = topInsetPx.toFloat(),
    focusCenterRatio: Float = 0.44f,
    typography: LyricTypography = remember { LyricTypography() },
    fontWeight: Int = 0,
    blurRadiusOffsetPx: Int = 0,
    lyricOffsetMs: Long = 0L,
    acrylicEnabled: Boolean = true,
    acrylicEdgeColor: Color = Color(0xFF141820),
    lyricBlendMode: LyricBlendMode = LyricBlendMode.MEILOX_PLUS,
    blendSeedColor: Color = Color.White,
    backdropLuminance: Float = 0.25f,
    hazeState: HazeState? = null,
    onSingleTapLyrics: (() -> Unit)? = null,
    onUserScrollLyrics: ((isScrolling: Boolean) -> Unit)? = null,
    onCopyLyricLine: ((primaryText: String, translationText: String) -> Unit)? = null,
    onSearchOnlineLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lyricsView = remember { NativeLyricsView(context) }
    var containerHeightPx by remember { mutableIntStateOf(0) }
    var lastVersion by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastTrans by remember { mutableStateOf<Boolean?>(null) }
    var lastPron by remember { mutableStateOf<Boolean?>(null) }
    var lastBlur by remember { mutableStateOf<Boolean?>(null) }
    var lastBlurOffset by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastLight by remember { mutableStateOf<Boolean?>(null) }
    var lastWeight by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastOffsetMs by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var lastTopInset by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastTopObs by remember { mutableFloatStateOf(-1f) }
    var lastBottomObs by remember { mutableFloatStateOf(-1f) }
    var lastFocusPx by remember { mutableFloatStateOf(-1f) }
    var lastTypography by remember { mutableStateOf<LyricTypography?>(null) }
    var lastPhrases by remember { mutableStateOf<Set<String>?>(null) }
    var lastBlendMode by remember { mutableStateOf<LyricBlendMode?>(null) }
    var lastBlendSeedArgb by remember { mutableIntStateOf(0) }
    var lastBlendLum by remember { mutableFloatStateOf(-1f) }

    DisposableEffect(lyricsView) {
        viewModel.bindLyricsView(lyricsView)
        onDispose {
            viewModel.unbindLyricsView(lyricsView)
        }
    }

    val topObsDp = with(density) { topObstructionPx.coerceAtLeast(0f).toDp() }
    val botObsDp = with(density) { bottomObstructionPx.coerceAtLeast(0f).toDp() }

    Box(
        modifier = modifier.onSizeChanged { size ->
            containerHeightPx = size.height
        },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    (lyricsView.parent as? ViewGroup)?.removeView(lyricsView)
                    lyricsView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    addView(
                        lyricsView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
            },
            update = {
                lyricsView.requireDoubleTapToSeek = true
                lyricsView.showRowPressHighlight = false
                lyricsView.edgeBlurHideEnabled = !lightweightMode
                lyricsView.onSingleTap = onSingleTapLyrics
                lyricsView.onUserScrollStateChanged = onUserScrollLyrics
                lyricsView.onFocusLineChanged = { _, primary, trans ->
                    viewModel.onActiveLyricLineChanged(primary, trans)
                }
                lyricsView.onLyricLineLongPress = if (onCopyLyricLine != null) {
                    { _, primary, translation ->
                        if (primary.isNotBlank()) {
                            onCopyLyricLine(primary, translation)
                            true
                        } else false
                    }
                } else null

                if (kotlin.math.abs(lastTopObs - topObstructionPx) > 0.5f) {
                    lastTopObs = topObstructionPx
                    lyricsView.setTopObstruction(topObstructionPx)
                }
                if (kotlin.math.abs(lastBottomObs - bottomObstructionPx) > 0.5f) {
                    lastBottomObs = bottomObstructionPx
                    lyricsView.setBottomObstruction(bottomObstructionPx)
                }

                val safeMarginPx = with(density) { 48.dp.toPx() }
                val targetFocusPx: Float? = if (containerHeightPx > 0) {
                    val usableStart = topObstructionPx.coerceAtLeast(0f)
                    val usableEnd = (containerHeightPx - bottomObstructionPx).coerceAtLeast(usableStart + 1f)
                    val usable = (usableEnd - usableStart).coerceAtLeast(1f)
                    val minFocus = (usableStart + safeMarginPx).coerceAtMost(usableStart + usable * 0.5f)
                    val maxFocus = (usableEnd - safeMarginPx).coerceAtLeast(minFocus)
                    (usableStart + usable * focusCenterRatio.coerceIn(0.20f, 0.72f))
                        .coerceIn(minFocus, maxFocus)
                } else null

                val focusChanged = targetFocusPx != null && kotlin.math.abs(targetFocusPx - lastFocusPx) > 1f
                if (lastTopInset != topInsetPx || focusChanged || lastTypography != typography) {
                    lastTopInset = topInsetPx
                    lastFocusPx = targetFocusPx ?: -1f
                    lastTypography = typography
                    lyricsView.setViewport(
                        focusCenterPx = targetFocusPx,
                        typography = typography,
                        topInsetPx = topInsetPx,
                    )
                }
                if (lastWeight != fontWeight) {
                    lastWeight = fontWeight
                    lyricsView.setFontWeight(fontWeight)
                }
                if (lastOffsetMs != lyricOffsetMs) {
                    lastOffsetMs = lyricOffsetMs
                    lyricsView.lyricOffsetMs = lyricOffsetMs
                }
                if (lastPhrases != protectedPhrases) {
                    lastPhrases = protectedPhrases
                    lyricsView.setProtectedPhrases(protectedPhrases)
                }
                if (lastVersion != lyricVersion) {
                    lastVersion = lyricVersion
                    if (preparedSong != null) {
                        lyricsView.setPreparedSong(
                            preparedSong,
                            viewModel.player.currentPosition.coerceAtLeast(0L),
                            viewModel.player.isPlaying,
                        )
                    } else {
                        lyricsView.setSong(null)
                    }
                }
                if (lastTrans != showTranslation || lastPron != showPronunciation) {
                    lastTrans = showTranslation
                    lastPron = showPronunciation
                    lyricsView.showAnnotations(showTranslation, showPronunciation)
                }
                if (lastBlur != distanceBlur || lastBlurOffset != blurRadiusOffsetPx) {
                    lastBlur = distanceBlur
                    lastBlurOffset = blurRadiusOffsetPx
                    lyricsView.setDistanceBlur(distanceBlur, blurRadiusOffsetPx)
                }
                if (lastLight != lightweightMode) {
                    lastLight = lightweightMode
                    lyricsView.setLightweightMode(lightweightMode)
                }
                val seedArgb = blendSeedColor.toArgb()
                if (lastBlendMode != lyricBlendMode || lastBlendSeedArgb != seedArgb ||
                    kotlin.math.abs(lastBlendLum - backdropLuminance) > 0.02f || lastLight != lightweightMode
                ) {
                    lastBlendMode = lyricBlendMode
                    lastBlendSeedArgb = seedArgb
                    lastBlendLum = backdropLuminance
                    lyricsView.setColorBlend(lyricBlendMode, seedArgb, backdropLuminance)
                }
            },
        )

        if (!hasLyrics) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topObsDp, bottom = botObsDp)
                    .then(
                        if (onSingleTapLyrics != null) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSingleTapLyrics,
                        ) else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    FluentText(
                        text = "当前曲目暂无歌词",
                        style = FluentTheme.typography.title,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Spacer(Modifier.height(6.dp))
                    FluentText(
                        text = "支持 网易云 YRC / AMLL TTML / QQ QRC / LrcLib 在线匹配",
                        style = FluentTheme.typography.caption,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FluentAccentButton(onClick = onSearchOnlineLyrics) {
                            FluentText(
                                text = "歌词选择",
                                style = FluentTheme.typography.bodyStrong,
                                color = FluentTheme.colors.onAccent,
                            )
                        }
                        FluentStandardButton(
                            onClick = onImportLyrics,
                            backgroundColor = Color.White.copy(alpha = 0.14f),
                            borderColor = Color.White.copy(alpha = 0.22f),
                        ) {
                            FluentText(
                                text = "本地导入",
                                style = FluentTheme.typography.bodyStrong,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
