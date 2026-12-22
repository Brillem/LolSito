package com.example.lolsito.core.ui

import com.example.lolsito.core.model.MatchResultDisplay
import com.example.lolsito.core.model.Team

/**
 * What a screen reader says of a match card, in one sentence instead of a codes, logos and dashes puzzle: the
 * teams, "live", the [score] in words, the winner, the [favorites] among the teams and then the [details] in order.
 *
 * It only repeats what the card shows: [result] and [score] are the displayed ones, so with no-spoilers mode on they
 * already carry no score nor winner, and [resultHidden] says that there is one to reveal.
 */
fun matchDescription(
    teams: List<Team>,
    result: MatchResultDisplay,
    score: String?,
    details: List<String?>,
    live: Boolean = false,
    favorites: List<String> = emptyList(),
    resultHidden: Boolean = false,
): String {
    val hasTeams = teams.size >= 2
    return buildList {
        add(if (hasTeams) "${teams[0].name} versus ${teams[1].name}" else "Teams to be decided")
        if (live) add("live")
        if (resultHidden) add("result hidden")
        score?.let(::spokenScore)?.let(::add)
        if (hasTeams) result.winnerIndex?.let { add("${teams[it].name} won") }
        if (favorites.isNotEmpty()) add("favorite: ${favorites.joinToString(" and ")}")
        details.filterNot { it.isNullOrBlank() }.forEach { add(spokenFormat(it!!)) }
    }.joinToString(", ")
}

/** "2 - 1" as "2 to 1"; null for a text that is not a score ("vs"). */
fun spokenScore(score: String): String? =
    SCORE.matchEntire(score.trim())?.destructured?.let { (first, second) -> "$first to $second" }

private fun spokenFormat(detail: String): String = detail.replace(BEST_OF, "best of $1")

private val SCORE = Regex("""(\d+)\s*-\s*(\d+)""")
private val BEST_OF = Regex("""\bBo(\d+)\b""")
