package com.example.lolsito.core.ui

import com.example.lolsito.core.model.MatchOutcome
import com.example.lolsito.core.model.MatchResultDisplay
import com.example.lolsito.core.model.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MatchDescriptionTest {

    private val teams = listOf(
        Team("T1", "T1", null, MatchOutcome.WIN, 2),
        Team("Gen.G", "GEN", null, MatchOutcome.LOSS, 1),
    )
    private val finished = MatchResultDisplay(score = "2 - 1", winnerIndex = 0, formatLabel = "Bo3")

    @Test
    fun `a finished match says its teams, score and winner`() {
        assertEquals(
            "T1 versus Gen.G, 2 to 1, T1 won, 10:00 AM, Worlds, best of 3",
            matchDescription(teams, finished, score = "2 - 1", details = listOf("10:00 AM", "Worlds", "Bo3")),
        )
    }

    @Test
    fun `a hidden result says neither score nor winner`() {
        val hidden = finished.copy(score = null, winnerIndex = null)

        val text = matchDescription(teams, hidden, score = "vs", details = listOf("Worlds"), resultHidden = true)

        assertEquals("T1 versus Gen.G, result hidden, Worlds", text)
        assertFalse(text.contains("won"))
    }

    @Test
    fun `a live match says so before its score`() {
        val live = MatchResultDisplay(null, null, "Bo5")

        assertEquals("T1 versus Gen.G, live, 1 to 0, Worlds", matchDescription(teams, live, score = "1 - 0", details = listOf("Worlds"), live = true))
        assertEquals("T1 versus Gen.G, live", matchDescription(teams, live, score = "vs", details = emptyList(), live = true))
    }

    @Test
    fun `favorites are named and blank details are left out`() {
        val upcoming = MatchResultDisplay(null, null, null)

        assertEquals(
            "T1 versus Gen.G, favorite: T1, in 2h, 10:00 AM",
            matchDescription(teams, upcoming, score = null, details = listOf("in 2h", null, " ", "10:00 AM"), favorites = listOf("T1")),
        )
    }

    @Test
    fun `a match without both teams is still to be decided`() {
        assertEquals("Teams to be decided, Finals", matchDescription(emptyList(), MatchResultDisplay(null, null, null), null, listOf("Finals")))
    }
}
