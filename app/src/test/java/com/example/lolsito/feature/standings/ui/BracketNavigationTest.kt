package com.example.lolsito.feature.standings.ui

import com.example.lolsito.core.model.Match
import com.example.lolsito.core.model.MatchOutcome
import com.example.lolsito.core.model.MatchState
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.standings.domain.SectionMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rounds of a bracket, a team's way through it, and what it shows with results hidden. */
class BracketNavigationTest {

    private fun team(code: String, outcome: MatchOutcome? = null, wins: Int? = null) = Team("$code Esports", code, null, outcome, wins, id = code)

    /** "T1 3-2 BFX" is a finished match, "T1 v BFX" one still to play and "T1 1:0 BFX" one being played. */
    private fun match(text: String): StandingsRow.MatchRow {
        val (first, middle, second) = text.split(" ")
        val (state, teams) = when {
            '-' in middle -> {
                val (a, b) = middle.split("-").map(String::toInt)
                val won = a > b
                MatchState.COMPLETED to listOf(
                    team(first, if (won) MatchOutcome.WIN else MatchOutcome.LOSS, a),
                    team(second, if (won) MatchOutcome.LOSS else MatchOutcome.WIN, b),
                )
            }
            ':' in middle -> MatchState.IN_PROGRESS to middle.split(":").map(String::toInt).let { (a, b) -> listOf(team(first, wins = a), team(second, wins = b)) }
            else -> MatchState.UNSTARTED to listOf(team(first), team(second))
        }
        return StandingsRow.MatchRow(text, SectionMatch(state, Match(text, teams, null)))
    }

    private fun column(vararg cells: Pair<String, List<String>>) =
        BracketColumn(cells.map { (name, matches) -> BracketColumnCell(name, matches.map(::match)) })

    /** LCK Split 3 2026, Regional Championship. */
    private val lck = listOf(
        column("Round 1" to listOf("BFX 2-3 T1", "KT 3-0 DK")),
        column("Upper Bracket - Round 2" to listOf("GEN 3-0 KT", "T1 2-3 HLE"), "Lower Bracket - Round 1" to listOf("BFX 2-3 DK")),
        column("Lower Bracket - Round 2" to listOf("KT 1-3 DK")),
        column("Loser's Bracket - Round 3" to listOf("DK 1-3 T1")),
        column("Upper Bracket - Finals" to listOf("HLE 1-3 GEN")),
        column("Lower Bracket - Finals" to listOf("HLE 3-1 T1")),
        column("Finals" to listOf("GEN 3-1 HLE")),
    )

    private fun BracketColumn.codes() = cells.flatMap { it.matches }.map { row -> row.sectionMatch.match.teams.map { it.code } }

    @Test
    fun `a round is named after its only cell, shortened, or by its number when it holds several`() {
        assertEquals(
            listOf("Round 1", "Round 2", "Lower round 2", "Lower round 3", "Upper finals", "Lower finals", "Finals"),
            roundLabels(lck),
        )
    }

    @Test
    fun `other names stay as the api gives them and a blank one falls back to its number`() {
        val columns = listOf(column("Quarterfinals" to emptyList()), column("" to emptyList()), column("Grand Final" to emptyList()))

        assertEquals(listOf("Quarterfinals", "Round 2", "Grand Final"), roundLabels(columns))
    }

    @Test
    fun `a finished bracket opens on its last round`() {
        assertEquals(6, currentRound(lck))
        assertEquals(0, currentRound(emptyList()))
    }

    @Test
    fun `a bracket being played opens on its live match, else on the first round with a match to play`() {
        val quarters = column("Quarterfinals" to listOf("BLG 3-0 DK", "T1 3-1 KC"))
        val final = column("Finals" to listOf("TBD v TBD"))

        assertEquals(1, currentRound(listOf(quarters, column("Semifinals" to listOf("BLG v T1")), final)))
        assertEquals(1, currentRound(listOf(column("Round 1" to listOf("BLG v DK")), column("Round 2" to listOf("T1 1:0 KC")), final)))
        assertEquals(0, currentRound(listOf(column("Round 1" to listOf("BLG 3-0 DK", "T1 v KC")), final)))
    }

    @Test
    fun `a step scrolls only as far as its card needs to clear the bars`() {
        fun scroll(cardTop: Float, viewport: Float = 600f) = stepScroll(cardTop, cardHeight = 100f, viewport, coveredTop = 50f, coveredBottom = 90f)

        assertEquals(0f, scroll(50f), 0f)
        assertEquals(0f, scroll(410f), 0f)
        assertEquals(-30f, scroll(20f), 0f)
        assertEquals(90f, scroll(500f), 0f)
        // Not enough room for the card between the bars: its top wins.
        assertEquals(150f, scroll(200f, viewport = 200f), 0f)
    }

    @Test
    fun `a swiss round without a title is called by its number`() {
        assertEquals(listOf("Round 1", "Round 2"), swissRoundLabels(listOf(SwissColumn("Round 1", emptyList(), emptyList()), SwissColumn(" ", emptyList(), emptyList()))))
    }

    @Test
    fun `a swiss stage opens by the same rule`() {
        fun round(vararg matches: String) = SwissColumn("Round", matches.map(::match), emptyList())

        assertEquals(1, currentSwissRound(listOf(round("BLG 1-0 DK"), round("BLG 1-0 T1"))))
        assertEquals(1, currentSwissRound(listOf(round("BLG 1-0 DK"), round("BLG v T1"), round("TBD v TBD"))))
        assertEquals(0, currentSwissRound(emptyList()))
    }

    @Test
    fun `the teams of a bracket are listed once, favorites first, without placeholders`() {
        assertEquals(listOf("BFX", "T1", "KT", "DK", "GEN", "HLE"), bracketTeams(lck, emptyList()).map { it.code })
        assertEquals(listOf("HLE", "BFX", "T1", "KT", "DK", "GEN"), bracketTeams(lck, listOf("HLE Esports")).map { it.code })
        assertEquals(emptyList<Team>(), bracketTeams(listOf(column("Finals" to listOf("TBD v TBD"))), emptyList()))
    }

    @Test
    fun `a team's path is every match it plays, with how each one ended`() {
        val path = bracketPath(lck, "HLE")

        assertEquals(listOf("T1 2-3 HLE", "HLE 1-3 GEN", "HLE 3-1 T1", "GEN 3-1 HLE"), path.map { it.match.key })
        assertEquals(listOf(1, 4, 5, 6), path.map { it.column })
        assertEquals(listOf(true, false, true, false), path.map { it.won })
        assertEquals("Upper Bracket - Finals", path[1].round)
        assertEquals(emptyList<BracketStep>(), bracketPath(lck, "BLG"))
    }

    @Test
    fun `a step says how the match went for the team`() {
        val path = bracketPath(lck, "HLE")

        assertEquals("Won 3 - 2 against T1 · 1 of 4", stepSummary(path, 0))
        assertEquals("Lost 1 - 3 against GEN · 2 of 4", stepSummary(path, 1))
    }

    @Test
    fun `a step still to play or being played has no result`() {
        val path = bracketPath(
            listOf(
                column("Round 1" to listOf("T1 1:0 KC")),
                column("Round 2" to listOf("T1 v GEN")),
                column("Round 3" to listOf("TBD v T1")),
            ),
            "T1",
        )

        assertEquals(listOf(null, null, null), path.map { it.won })
        assertEquals("Live against KC · 1 of 3", stepSummary(path, 0))
        assertEquals("Against GEN · 2 of 3", stepSummary(path, 1))
        assertEquals("Opponent to be decided · 3 of 3", stepSummary(path, 2))
    }

    @Test
    fun `with results hidden a team that already played does not show again`() {
        val hidden = lck.concealingAdvancedTeams()

        assertEquals(listOf(listOf("BFX", "T1"), listOf("KT", "DK")), hidden[0].codes())
        // GEN and HLE enter here, so nothing gives away how they got in.
        assertEquals(listOf(listOf("GEN", "TBD"), listOf("TBD", "HLE"), listOf("TBD", "TBD")), hidden[1].codes())
        hidden.drop(2).forEach { column -> assertTrue(column.codes().flatten().all { it == "TBD" }) }
        assertEquals(lck.map { c -> c.cells.map { it.name } }, hidden.map { c -> c.cells.map { it.name } })
    }

    @Test
    fun `a match with a hidden team keeps its key, says so and does not open`() {
        val hidden = lck.concealingAdvancedTeams()
        val first = hidden[0].cells[0].matches[0]
        val half = hidden[1].cells[0].matches[0]

        assertTrue(first.isNavigable)
        assertFalse(half.isNavigable)
        assertEquals("GEN 3-0 KT", half.key)
        assertEquals("GEN Esports versus hidden team, result hidden", half.description(noSpoilers = true, favoriteNames = listOf("KT Esports")))
    }

    @Test
    fun `a slot the api has not filled is not a hidden team`() {
        val hidden = listOf(column("Semifinals" to listOf("BLG v T1")), column("Finals" to listOf("TBD v TBD"))).concealingAdvancedTeams()

        assertTrue(hidden[1].cells[0].matches[0].isNavigable)
        assertFalse(hidden.any { c -> c.cells.any { cell -> cell.matches.any { it.concealed } } })
    }
}
