package com.example.lolsito.feature.match.ui

import com.example.lolsito.core.model.MatchResultDisplay
import com.example.lolsito.core.model.MatchState
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.match.domain.CalendarEvent
import com.example.lolsito.feature.match.domain.GameStatsLink
import com.example.lolsito.feature.match.domain.MatchGame
import com.example.lolsito.feature.match.domain.WatchLink
import com.example.lolsito.feature.match.domain.calendarEventOf
import java.time.Instant
import com.example.lolsito.feature.schedule.domain.liveScoreLabel

/**
 * What Match detail shows of the result. With [MatchDetailUiState.Content.resultsHidden] the score, the winner and
 * every game's state (and what gives it away: the Watch and stats buttons, the count of games played) are left out;
 * "Watch live" and the series format stay.
 */
val MatchDetailUiState.Content.displayedResult: MatchResultDisplay
    get() = if (resultsHidden) detail.result.copy(score = null, winnerIndex = null) else detail.result

/** Center text of the header: the score, the current one while the series is in progress ([headerIsLive]), otherwise "vs". */
val MatchDetailUiState.Content.headerLabel: String
    get() = displayedResult.score ?: (if (headerIsLive) liveScoreLabel(detail.teams) else null) ?: "vs"

val MatchDetailUiState.Content.headerIsLive: Boolean
    get() = !resultsHidden && displayedResult.score == null && detail.state == MatchState.IN_PROGRESS

/**
 * What a screen reader says of the header's center, and announces when it changes while the series is being played:
 * "Live, T1 1, Gen.G 0". Hidden results say so, whether the series is over or not.
 */
val MatchDetailUiState.Content.headerDescription: String
    get() {
        val scored = headerLabel != "vs"
        val state = when {
            detail.state == MatchState.UNSTARTED -> "Not started"
            resultsHidden -> "Result hidden"
            headerIsLive -> "Live"
            scored -> "Final"
            else -> "Result unknown"
        }
        val scores = if (scored) detail.teams.take(2).map { "${it.name} ${it.gameWins}" } else emptyList()
        return (listOf(state) + scores).joinToString(", ")
    }

val MatchDetailUiState.Content.showsGameState: Boolean get() = !resultsHidden

/** Hidden results list every game, unneeded ones too: how many were played would give the score away. */
val MatchDetailUiState.Content.displayedGames: List<MatchGame>
    get() = if (resultsHidden) detail.games else detail.visibleGames

val MatchDetailUiState.Content.displayedGameKeys: List<String>
    get() = if (resultsHidden) detail.keysOf(detail.games) else detail.gameKeys

fun MatchDetailUiState.Content.watchLinkFor(game: MatchGame): WatchLink? = game.vodLink.takeIf { !resultsHidden }

fun MatchDetailUiState.Content.statsLinkFor(game: MatchGame): GameStatsLink? =
    game.statsLink(detail.teams).takeIf { !resultsHidden }

/** "Watch live" is not a result, so it stays while hidden. */
val MatchDetailUiState.Content.liveLink: WatchLink? get() = detail.liveLink

/** Id to open this team's profile with, or null when it is not tappable: no id, or a "TBD" placeholder. */
fun Team.profileId(): String? = id?.takeIf { it.isNotBlank() && it != "0" && code != "TBD" }

/** The games list (title included) is left out until the series starts: before that every game only says "Upcoming". */
val MatchDetailUiState.Content.showsGames: Boolean get() = detail.state != MatchState.UNSTARTED

/** The head to head is context for a series still to be decided, so a finished series leaves it out. */
val MatchDetailUiState.Content.showsHeadToHead: Boolean get() = detail.state != MatchState.COMPLETED

/**
 * What "Add to calendar" opens the calendar with, or null when the button is not shown: only a series that has
 * not started and whose [startTime] is known has one. A start time is not a result, so hidden results change nothing.
 */
fun MatchDetailUiState.Content.calendarEvent(startTime: Instant?): CalendarEvent? = calendarEventOf(detail, startTime)
