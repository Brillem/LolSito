package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.relocation.BringIntoViewRequester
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.standings.domain.identity
import androidx.compose.ui.unit.dp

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
    /** The part of the list to bring into view for a step: its card, with what the bars over and under it cover. */
    private val stepArea: (barHeight: Int) -> Rect,
    private val followedState: MutableState<String?>,
    private val stepState: MutableIntState,
    /** Outlives this state, which is made again when the standings are refreshed under a bar that stays as it is. */
    barHeightState: MutableIntState,
) {
    val followed: Team? by derivedStateOf { teams.firstOrNull { it.identity == followedState.value } }

    val path: List<BracketStep> by derivedStateOf { followed?.let { bracketPath(columns, it.identity) }.orEmpty() }

    val step: Int get() = stepState.intValue.coerceIn(0, path.lastIndex.coerceAtLeast(0))

    /** Attached to the card of the current [step], to scroll the page to it. */
    internal val stepCard = BringIntoViewRequester()

    /** How much of the end of the list the bar floating over it covers, in pixels. */
    internal var barHeight by barHeightState

    /** Starts at the team's first match; null goes back to the whole bracket. */
    suspend fun follow(team: Team?) {
        followedState.value = team?.identity
        goToStep(0)
    }

    suspend fun goToStep(index: Int) {
        stepState.intValue = index
        val column = path.getOrNull(index)?.column ?: return
        withFrameNanos {} // Until the card of the new step holds the requester.
        rounds.goTo(column)
        stepCard.bringIntoView(stepArea(barHeight))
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
        val barHeight = remember { mutableIntStateOf(0) }
        remember(columns, teams, rounds, size, density) {
            BracketState(
                columns = columns,
                teams = teams,
                resultsHidden = noSpoilers && columns.any { c -> c.cells.any { cell -> cell.matches.any { it.concealed } } },
                rounds = rounds,
                stepArea = { bar ->
                    with(density) { Rect(0f, -ROUNDS_BAR_ROOM.toPx(), size.cardWidth.toPx(), size.cardHeight.toPx() + bar) }
                },
                followedState = followed,
                stepState = step,
                barHeightState = barHeight,
            )
        }
    }
}

/** What the rounds bar, which stays at the top of the list, may cover. */
private val ROUNDS_BAR_ROOM = 56.dp
