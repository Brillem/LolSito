package com.example.lolsito.feature.standings.ui

import com.example.lolsito.core.model.Match
import com.example.lolsito.core.model.MatchOutcome
import com.example.lolsito.core.model.MatchState
import com.example.lolsito.core.model.Team
import com.example.lolsito.feature.standings.domain.Ranking
import com.example.lolsito.feature.standings.domain.SectionMatch
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a screen reader says of table rows and match cards. */
class StandingsDescriptionsTest {

    private val t1 = Team("T1", "T1", null, MatchOutcome.WIN, 3, id = "1")
    private val gen = Team("Gen.G", "GEN", null, MatchOutcome.LOSS, 1, id = "2")

    private fun match(state: MatchState, vararg teams: Team) =
        StandingsRow.MatchRow("k", SectionMatch(state, Match("m", teams.toList(), null)))

    @Test
    fun `a table row says its place, team and record`() {
        assertEquals("Place 1, T1, 9 wins, 1 loss", StandingsRow.RankingRow("k", Ranking(1, t1, 9, 1)).description(favorite = false))
        assertEquals("Place 1, T1, favorite, 9 wins, 1 loss", StandingsRow.RankingRow("k", Ranking(1, t1, 9, 1)).description(favorite = true))
    }

    @Test
    fun `a table row without place or record says only the team`() {
        assertEquals("T1", StandingsRow.RankingRow("k", Ranking(null, t1, null, null)).description(favorite = false))
    }

    @Test
    fun `a finished match says its score and winner`() {
        assertEquals(
            "T1 versus Gen.G, 3 to 1, T1 won, favorite: Gen.G",
            match(MatchState.COMPLETED, t1, gen).description(noSpoilers = false, favoriteNames = listOf("Gen.G")),
        )
    }

    @Test
    fun `no spoilers hides the result from screen readers too`() {
        assertEquals("T1 versus Gen.G, result hidden", match(MatchState.COMPLETED, t1, gen).description(noSpoilers = true, favoriteNames = emptyList()))
        assertEquals("T1 versus Gen.G, live", match(MatchState.IN_PROGRESS, t1, gen).description(noSpoilers = true, favoriteNames = emptyList()))
    }

    @Test
    fun `an undecided match has no teams to name`() {
        assertEquals("Teams to be decided", match(MatchState.UNSTARTED).description(noSpoilers = false, favoriteNames = emptyList()))
    }
}
