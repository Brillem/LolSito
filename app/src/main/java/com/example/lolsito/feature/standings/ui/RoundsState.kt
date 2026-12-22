package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.lolsito.core.ui.Spacing
import kotlin.math.abs
import kotlin.math.roundToInt

/** Columns of rounds side by side, a bracket's or a Swiss stage's, and the [round] in the middle of the screen. */
@Stable
class RoundsState internal constructor(
    /** What the bar calls each round. */
    val labels: List<String>,
    /** False when every column fits, so there is nowhere to jump to. */
    val isScrollable: Boolean,
    val scroll: ScrollState,
    /** The scroll that puts each column in the middle, before the ends limit it. */
    private val centers: List<Int>,
    /** The last round the user was on, kept through rotation. */
    private val roundState: MutableIntState,
) {
    /**
     * The round in the middle. At the end several can share the furthest scroll: there the one asked for counts, and
     * without one, the last.
     */
    val round: Int by derivedStateOf {
        val here = scroll.value
        val asked = roundState.intValue
        if (asked in centers.indices && target(asked) == here) return@derivedStateOf asked
        val distances = centers.indices.map { abs(target(it) - here) }
        val nearest = distances.minOrNull() ?: return@derivedStateOf 0
        if (here > 0 && here == scroll.maxValue) distances.lastIndexOf(nearest) else distances.indexOf(nearest)
    }

    private fun target(column: Int): Int = centers[column].coerceIn(0, scroll.maxValue)

    suspend fun goTo(column: Int) {
        scroll.animateScrollTo(target(column))
        roundState.intValue = column
    }

    /** Remembers the round the columns were dragged to; never returns. */
    internal suspend fun keepRound() = snapshotFlow { if (scroll.isScrollInProgress) null else round }
        .collect { settled -> if (settled != null) roundState.intValue = settled }

    /** A drag or fling ends with a round in the middle, one round further at most. */
    internal val snapping = object : SnapLayoutInfoProvider {
        override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float = 0f

        override fun calculateSnapOffset(velocity: Float): Float {
            val distances = centers.indices.map { (target(it) - scroll.value).toFloat() }
            val ahead = when {
                velocity > 0 -> distances.filter { it > 0 }.minOrNull()
                velocity < 0 -> distances.filter { it < 0 }.maxOrNull()
                else -> null
            }
            return ahead ?: distances.minByOrNull(::abs) ?: 0f
        }
    }
}

/**
 * The rounds named [labels], in columns as wide as a bracket's, in a list [viewport] wide. They open on [start]; [id]
 * tells one stage from another, since each opens on its own round.
 */
@Composable
internal fun rememberRoundsState(id: Any?, labels: List<String>, start: Int, viewport: Dp): RoundsState {
    val size = bracketSize()
    val density = LocalDensity.current
    val centers = remember(labels.size, size, viewport, density) {
        with(density) {
            List(labels.size) { (Spacing.Screen + size.step * it + size.cardWidth / 2 - viewport / 2).toPx().roundToInt() }
        }
    }
    return key(id) {
        val round = rememberSaveable { mutableIntStateOf(start) }
        // By round and not by pixels: in a window of another width the same round is elsewhere.
        val scroll = remember(centers) { ScrollState(centers.getOrElse(round.intValue) { 0 }.coerceAtLeast(0)) }
        val state = remember(labels, centers, scroll) {
            RoundsState(labels, isScrollable = Spacing.Screen * 2 + size.width(labels.size) > viewport, scroll, centers, round)
        }
        LaunchedEffect(state) { state.keepRound() }
        state
    }
}

/** The rounds of a Swiss stage; with [noSpoilers] on it opens on the first, since how far it got tells results. */
@Composable
internal fun rememberSwissRounds(row: StandingsRow.SwissRow, viewport: Dp, noSpoilers: Boolean): RoundsState = rememberRoundsState(
    id = row.rounds.firstOrNull()?.matches?.firstOrNull()?.key to noSpoilers,
    labels = remember(row) { swissRoundLabels(row.rounds) },
    start = if (noSpoilers) 0 else currentSwissRound(row.rounds),
    viewport = viewport,
)
