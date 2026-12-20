package io.github.zennmn.fluentplayer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class FluentLayoutClass {
    COMPACT_PORTRAIT,
    PHONE_LANDSCAPE,
    TABLET_PORTRAIT,
    TABLET_LANDSCAPE,
}

@Immutable
data class FluentWindowInfo(
    val layoutClass: FluentLayoutClass,
    val widthDp: Float,
    val heightDp: Float,
) {
    val isWide: Boolean
        get() = layoutClass != FluentLayoutClass.COMPACT_PORTRAIT

    val isShortHeight: Boolean
        get() = heightDp < 500f

    val useSideNavigation: Boolean
        get() = layoutClass != FluentLayoutClass.COMPACT_PORTRAIT

    val expandSideNavByDefault: Boolean
        get() = layoutClass == FluentLayoutClass.TABLET_LANDSCAPE

    val libraryColumns: Int
        get() = if (layoutClass == FluentLayoutClass.COMPACT_PORTRAIT) 1 else 2

    val twoColumnSettings: Boolean
        get() = widthDp >= 640f

    val useSplitNowPlaying: Boolean
        get() = layoutClass != FluentLayoutClass.COMPACT_PORTRAIT

    val useDesktopTransportBar: Boolean
        get() = layoutClass == FluentLayoutClass.TABLET_PORTRAIT ||
            layoutClass == FluentLayoutClass.TABLET_LANDSCAPE
}

fun resolveFluentWindowInfo(widthDp: Float, heightDp: Float): FluentWindowInfo {
    val minDim = minOf(widthDp, heightDp)
    val layoutClass = when {
        minDim >= 520f && widthDp >= 600f -> {
            if (widthDp >= heightDp) FluentLayoutClass.TABLET_LANDSCAPE
            else FluentLayoutClass.TABLET_PORTRAIT
        }
        widthDp > heightDp && widthDp >= 520f -> FluentLayoutClass.PHONE_LANDSCAPE
        else -> FluentLayoutClass.COMPACT_PORTRAIT
    }
    return FluentWindowInfo(
        layoutClass = layoutClass,
        widthDp = widthDp,
        heightDp = heightDp,
    )
}

val LocalFluentWindowInfo = staticCompositionLocalOf {
    resolveFluentWindowInfo(390f, 844f)
}
