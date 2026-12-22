package com.example.lolsito.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** How strong a team's color is at its strongest point of a header. */
const val ACCENT_GLOW_ALPHA = 0.38f

/** The accent as it glows: scaled by its own alpha, so the glow fades in with the color. */
fun Color.asGlow(): Color = copy(alpha = alpha * ACCENT_GLOW_ALPHA)

/** How far the first item of the list, its header, has scrolled away: 0 at the top, 1 once it is gone. */
fun LazyListState.headerScrolledFraction(): Float {
    if (firstVisibleItemIndex > 0) return 1f
    val height = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return 0f
    return if (height == 0) 0f else (firstVisibleItemScrollOffset / height.toFloat()).coerceIn(0f, 1f)
}

/**
 * Continues the glow of the header under a top bar into the bar, fading out towards its top, so the color has no hard
 * edge. [glow] draws the header's color at the point that touches the bar, given how far the header has scrolled.
 */
fun Modifier.topBarGlow(list: LazyListState, background: Color, glow: DrawScope.(scrolled: Float) -> Unit): Modifier = drawBehind {
    glow(list.headerScrolledFraction())
    drawRect(Brush.verticalGradient(0f to background, 1f to background.copy(alpha = 0f)))
}
