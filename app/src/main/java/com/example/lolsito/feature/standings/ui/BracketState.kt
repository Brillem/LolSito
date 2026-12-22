package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.lolsito.core.model.Team
import com.example.lolsito.core.ui.Spacing
import com.example.lolsito.feature.standings.domain.identity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the user is in a bracket: the [round] in the middle of the screen and the team being [followed], with the
 * [step] of its [path] in sight. It is kept outside the list row that draws the tree, because the bar that walks a
 * team's matches floats over the list.
 */
@Stable
class BracketState internal constructor(
    /** The columns to draw: with [resultsHidden], without the teams that would tell who won. */
    val columns: List<BracketColumn>,
    val teams: List<Team>,
    val resultsHidden: Boolean,
    /** False when the whole tree fits, so there is nowhere to jump to. */
    val showsRounds: Boolean,
    val scroll: ScrollState,
    /** The scroll that puts each column in the middle, before the ends of the tree limit it. */
    private val centers: List<Int>,
    private val cardSize: Size,
    /** The last round the user was on, kept through rotation. */
    private val roundState: MutableIntState,
    private val followedState: MutableState<String?>,
    private val stepState: MutableIntState,
    /** Outlives this state, which is made again when the standings are refreshed under a bar that stays as it is. */
    barHeightState: MutableIntState,
) {
    val labels: List<String> = roundLabels(columns)

    val followed: Team? by derivedStateOf { teams.firstOrNull { it.identity == followedState.value } }

    val path: List<BracketStep> by derivedStateOf { followed?.let { bracketPath(columns, it.identity) }.orEmpty() }

    val step: Int get() = stepState.intValue.coerceIn(0, path.lastIndex.coerceAtLeast(0))

    /**
     * The round in the middle. At the end of the tree several can share the furthest scroll: there the one asked for
     * counts, and without one, the last.
     */
    val round: Int by derivedStateOf {
        val here = scroll.value
        val asked = roundState.intValue
        if (asked in centers.indices && target(asked) == here) return@derivedStateOf asked
        val distances = centers.indices.map { abs(target(it) - here) }
        val nearest = distances.minOrNull() ?: return@derivedStateOf 0
        if (here > 0 && here == scroll.maxValue) distances.lastIndexOf(nearest) else distances.indexOf(nearest)
    }

    /** Attached to the card of the current [step], to scroll the page down to it. */
    internal val stepCard = BringIntoViewRequester()

    /** How much of the end of the list the bar floating over it covers, in pixels. */
    internal var barHeight by barHeightState

    private fun target(column: Int): Int = centers[column].coerceIn(0, scroll.maxValue)

    suspend fun goToRound(column: Int) {
        scroll.animateScrollTo(target(column))
        roundState.intValue = column
    }

    /** Remembers the round the tree was dragged to; never returns. */
    internal suspend fun keepRound() = snapshotFlow { if (scroll.isScrollInProgress) null else round }
        .collect { settled -> if (settled != null) roundState.intValue = settled }

    /** Starts at the team's first match; null goes back to the whole bracket. */
    suspend fun follow(team: Team?) {
        followedState.value = team?.identity
        goToStep(0)
    }

    suspend fun goToStep(index: Int) {
        stepState.intValue = index
        val column = path.getOrNull(index)?.column ?: return
        withFrameNanos {} // Until the card of the new step holds the requester.
        goToRound(column)
        // The card and the room the bar takes below it.
        stepCard.bringIntoView(Rect(Offset.Zero, cardSize.copy(height = cardSize.height + barHeight)))
    }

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
 * The state of the bracket [row] in a list [viewport] wide. It opens on the round being played ([currentRound]); with
 * [noSpoilers] on it opens on the first one and no team can be followed, since either would tell results.
 */
@Composable
internal fun rememberBracketState(
    row: StandingsRow.BracketRow,
    viewport: Dp,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
): BracketState {
    val columns = remember(row, noSpoilers) { if (noSpoilers) row.columns.concealingAdvancedTeams() else row.columns }
    val teams = remember(columns, favoriteNames, noSpoilers) { if (noSpoilers) emptyList() else bracketTeams(columns, favoriteNames) }
    val size = bracketSize()
    val density = LocalDensity.current
    val centers = remember(columns.size, size, viewport, density) {
        with(density) {
            List(columns.size) { (Spacing.Screen + size.step * it + size.cardWidth / 2 - viewport / 2).toPx().roundToInt() }
        }
    }
    // Two tournaments can share a row key, so the first match tells them apart: each opens on its own round.
    val firstMatch = row.columns.firstOrNull()?.cells?.firstOrNull()?.matches?.firstOrNull()?.key
    return key(firstMatch, noSpoilers) {
        val start = if (noSpoilers) 0 else currentRound(columns)
        val round = rememberSaveable { mutableIntStateOf(start) }
        // By round and not by pixels: in a window of another width the same round is elsewhere.
        val scroll = remember(centers) { ScrollState(centers.getOrElse(round.intValue) { 0 }.coerceAtLeast(0)) }
        val followed = rememberSaveable { mutableStateOf<String?>(null) }
        val step = rememberSaveable { mutableIntStateOf(0) }
        val barHeight = remember { mutableIntStateOf(0) }
        val state = remember(columns, teams, centers, scroll) {
            BracketState(
                columns = columns,
                teams = teams,
                resultsHidden = noSpoilers && columns.any { c -> c.cells.any { cell -> cell.matches.any { it.concealed } } },
                showsRounds = Spacing.Screen * 2 + size.width(columns.size) > viewport,
                scroll = scroll,
                centers = centers,
                cardSize = with(density) { Size(size.cardWidth.toPx(), size.cardHeight.toPx()) },
                roundState = round,
                followedState = followed,
                stepState = step,
                barHeightState = barHeight,
            )
        }
        LaunchedEffect(state) { state.keepRound() }
        state
    }
}
