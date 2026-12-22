package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.standings.domain.identity
import androidx.compose.ui.unit.dp

/**
 * Where things are on screen, to scroll the list to a card. It outlives [BracketState], which is made again when the
 * standings are refreshed, while what is on screen may stay where it was and not say so again.
 */
@Stable
internal class BracketPlaces {
    var list: LayoutCoordinates? = null

    /** The card of the current step. */
    var stepCard: LayoutCoordinates? = null

    /** How much of the end of the list the bar floating over it covers, in pixels. */
    var barHeight by mutableIntStateOf(0)
}

/**
 * Where the user is in a bracket: its [rounds] and the team being [followed], with the [step] of its [path] in sight.
 * It is kept outside the list row that draws the tree, because the bar that walks a team's matches floats over the list.
 */
@Stable
class BracketState internal constructor(
    /** The columns to draw: with [resultsHidden], without the teams that would tell who won. */
    val columns: List<BracketColumn>,
    val teams: List<Team>,
    val resultsHidden: Boolean,
    val rounds: RoundsState,
    private val list: LazyListState,
    /** What the rounds bar, which stays at the top of the list, covers. */
    private val roundsBarHeight: Float,
    private val followedState: MutableState<String?>,
    private val stepState: MutableIntState,
    internal val places: BracketPlaces,
) {
    val followed: Team? by derivedStateOf { teams.firstOrNull { it.identity == followedState.value } }

    val path: List<BracketStep> by derivedStateOf { followed?.let { bracketPath(columns, it.identity) }.orEmpty() }

    val step: Int get() = stepState.intValue.coerceIn(0, path.lastIndex.coerceAtLeast(0))

    /** Starts at the team's first match; null goes back to the whole bracket. */
    suspend fun follow(team: Team?) {
        followedState.value = team?.identity
        goToStep(0)
    }

    suspend fun goToStep(index: Int) {
        stepState.intValue = index
        val column = path.getOrNull(index)?.column ?: return
        withFrameNanos {} // Until the card of the new step has said where it is.
        rounds.goTo(column)
        val viewport = places.list?.takeIf { it.isAttached } ?: return
        val card = places.stepCard?.takeIf { it.isAttached } ?: return
        val cardTop = viewport.localPositionOf(card, Offset.Zero).y
        list.animateScrollBy(
            stepScroll(cardTop, card.size.height.toFloat(), viewport.size.height.toFloat(), roundsBarHeight, places.barHeight.toFloat()),
        )
    }
}

/**
 * The state of the bracket [row] in a [list] that is [viewport] wide. It opens on the round being played ([currentRound]); with
 * [noSpoilers] on it opens on the first one and no team can be followed, since either would tell results.
 */
@Composable
internal fun rememberBracketState(
    row: StandingsRow.BracketRow,
    viewport: Dp,
    list: LazyListState,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
): BracketState {
    val columns = remember(row, noSpoilers) { if (noSpoilers) row.columns.concealingAdvancedTeams() else row.columns }
    val teams = remember(columns, favoriteNames, noSpoilers) { if (noSpoilers) emptyList() else bracketTeams(columns, favoriteNames) }
    val density = LocalDensity.current
    // Two tournaments can share a row key, so the first match tells them apart: each opens on its own round.
    val id = row.columns.firstOrNull()?.cells?.firstOrNull()?.matches?.firstOrNull()?.key to noSpoilers
    val rounds = rememberRoundsState(
        id = id,
        labels = remember(columns) { roundLabels(columns) },
        start = if (noSpoilers) 0 else currentRound(columns),
        viewport = viewport,
    )
    return key(id) {
        val followed = rememberSaveable { mutableStateOf<String?>(null) }
        val step = rememberSaveable { mutableIntStateOf(0) }
        val places = remember { BracketPlaces() }
        remember(columns, teams, rounds, list, density) {
            BracketState(
                columns = columns,
                teams = teams,
                resultsHidden = noSpoilers && columns.any { c -> c.cells.any { cell -> cell.matches.any { it.concealed } } },
                rounds = rounds,
                list = list,
                roundsBarHeight = with(density) { ROUNDS_BAR_HEIGHT.toPx() },
                followedState = followed,
                stepState = step,
                places = places,
            )
        }
    }
}

/** The least a row of chips and tabs takes, which is what it does take: their text grows inside. */
private val ROUNDS_BAR_HEIGHT = 48.dp
