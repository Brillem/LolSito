package com.example.lolsito.feature.standings.ui

import com.example.lolsito.core.model.MatchState
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.schedule.domain.isFavoriteIn
import com.example.lolsito.feature.standings.domain.identity
import com.example.lolsito.feature.standings.domain.isPlaceholder

/**
 * What the rounds bar calls each column: the title of its only cell, with "Upper Bracket - Round 2" said as
 * "Upper round 2", or "Round 2" for a column that holds cells of both brackets (or one without a title).
 */
fun roundLabels(columns: List<BracketColumn>): List<String> = columns.mapIndexed { index, column ->
    val name = column.cells.singleOrNull()?.name?.trim().orEmpty()
    if (name.isEmpty()) return@mapIndexed "Round ${index + 1}"
    val (bracket, round) = BRACKET_ROUND.matchEntire(name)?.destructured ?: return@mapIndexed name
    val side = if (bracket.equals("Upper", ignoreCase = true)) "Upper" else "Lower"
    "$side ${round.replaceFirstChar { it.lowercase() }}"
}

/** "Upper Bracket - Finals"; the API also writes "Loser's Bracket - Round 3" for a lower one. */
private val BRACKET_ROUND = Regex("""(Upper|Lower|Loser's|Losers) Bracket\s*-\s*(.+)""", RegexOption.IGNORE_CASE)

/** The column a bracket opens on: the one being played, else the first with a match to play, else the last. */
fun currentRound(columns: List<BracketColumn>): Int = currentOf(columns.map { it.matches })

/** What the rounds bar calls each round of a Swiss stage: its title, or its number without one. */
fun swissRoundLabels(rounds: List<SwissColumn>): List<String> = rounds.mapIndexed { index, round -> round.name.trim().ifEmpty { "Round ${index + 1}" } }

/** The round a Swiss stage opens on, by the same rule. */
fun currentSwissRound(rounds: List<SwissColumn>): Int = currentOf(rounds.map { it.matches })

private fun currentOf(rounds: List<List<StandingsRow.MatchRow>>): Int {
    fun firstWith(state: MatchState) = rounds.indexOfFirst { round -> round.any { it.sectionMatch.state == state } }.takeIf { it >= 0 }
    return firstWith(MatchState.IN_PROGRESS) ?: firstWith(MatchState.UNSTARTED) ?: rounds.lastIndex.coerceAtLeast(0)
}

/** The teams of a bracket, each once in the order they enter it, the favorites first; "TBD" slots are left out. */
fun bracketTeams(columns: List<BracketColumn>, favoriteNames: Collection<String>): List<Team> {
    val (favorites, others) = columns.flatMap { it.matches }
        .flatMap { it.sectionMatch.match.teams }
        .filterNot { it.isPlaceholder }
        .distinctBy { it.identity }
        .partition { it.isFavoriteIn(favoriteNames) }
    return favorites + others
}

/** One match of a team's way through a bracket: the title of its [round], its [column] and whether the team [won] it, null until decided. */
data class BracketStep(val match: StandingsRow.MatchRow, val round: String, val column: Int, val teamIndex: Int, val won: Boolean?)

/** Every match of the team with [teamIdentity], round by round: its way through both brackets. */
fun bracketPath(columns: List<BracketColumn>, teamIdentity: String): List<BracketStep> = columns.flatMapIndexed { index, column ->
    column.cells.flatMap { cell ->
        cell.matches.mapNotNull { row ->
            val teamIndex = row.sectionMatch.match.teams.indexOfFirst { !it.isPlaceholder && it.identity == teamIdentity }
            if (teamIndex < 0) null else BracketStep(row, cell.name, index, teamIndex, row.result.winnerIndex?.let { it == teamIndex })
        }
    }
}

/** "Lost 1 - 3 against GEN · 2 of 4": how the match at [index] of a path went for its team. */
fun stepSummary(path: List<BracketStep>, index: Int): String {
    val step = path[index]
    val teams = step.match.sectionMatch.match.teams
    val own = teams[step.teamIndex]
    val opponent = teams.getOrNull(1 - step.teamIndex)?.takeUnless { it.isPlaceholder }
    val score = if (own.gameWins != null && opponent?.gameWins != null) " ${own.gameWins} - ${opponent.gameWins}" else ""
    val outcome = when {
        opponent == null -> "Opponent to be decided"
        step.won == true -> "Won$score against ${opponent.code}"
        step.won == false -> "Lost$score against ${opponent.code}"
        step.match.isLive -> "Live against ${opponent.code}"
        else -> "Against ${opponent.code}"
    }
    return "$outcome · ${index + 1} of ${path.size}"
}

/**
 * How far to scroll a list [viewport] tall for a card at [cardTop] to clear the bars that cover its top and bottom, 0
 * when it already does. Without room for all of the card (a landscape phone with large text) its top goes first.
 */
fun stepScroll(cardTop: Float, cardHeight: Float, viewport: Float, coveredTop: Float, coveredBottom: Float): Float {
    val above = cardTop - coveredTop
    val below = cardTop + cardHeight - (viewport - coveredBottom)
    return when {
        above < 0 -> above
        below > 0 -> minOf(below, above)
        else -> 0f
    }
}

/**
 * The bracket as no-spoilers mode shows it. A team drawn again in a later round tells how its last match ended, so
 * from its second match on it reads "TBD"; a team's first match says nothing, not even in a late round it entered
 * directly. A match with such a slot does not open either, since its detail would name the team.
 */
fun List<BracketColumn>.concealingAdvancedTeams(): List<BracketColumn> {
    val seen = mutableSetOf<String>()
    return map { column ->
        val before = seen.toSet()
        column.copy(
            cells = column.cells.map { cell ->
                cell.copy(
                    matches = cell.matches.map { row ->
                        val match = row.sectionMatch.match
                        val teams = match.teams.map { team ->
                            if (team.isPlaceholder) return@map team
                            seen += team.identity
                            if (team.identity in before) HIDDEN_TEAM else team
                        }
                        if (teams.none { it === HIDDEN_TEAM }) row
                        else row.copy(sectionMatch = row.sectionMatch.copy(match = match.copy(teams = teams)), concealed = true)
                    },
                )
            },
        )
    }
}

private val HIDDEN_TEAM = Team(name = "hidden team", code = "TBD", imageUrl = null, outcome = null, gameWins = null, id = "0")

private val BracketColumn.matches: List<StandingsRow.MatchRow> get() = cells.flatMap { it.matches }
