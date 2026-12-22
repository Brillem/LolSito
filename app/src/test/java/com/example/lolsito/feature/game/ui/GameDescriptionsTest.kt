package com.example.lolsito.feature.game.ui

import com.example.lolsito.feature.game.domain.GameStats
import com.example.lolsito.feature.game.domain.GoldPoint
import com.example.lolsito.feature.game.domain.PlayerDetails
import com.example.lolsito.feature.game.domain.PlayerStats
import com.example.lolsito.feature.game.domain.TeamStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration

/** The comparison bars and what a screen reader says of a game. */
class GameDescriptionsTest {

    private fun game(isFinished: Boolean, blueKills: Int, redKills: Int, gold: Int = 1000) = GameStats(
        isFinished = isFinished,
        blueTeam = TeamStats(gold, blueKills, 0, 0, 0, emptyList()),
        redTeam = TeamStats(gold, redKills, 0, 0, 0, emptyList()),
    )

    @Test
    fun `the bar splits by each team's part of the total`() {
        assertEquals(0.75f, blueShare(3, 1)!!, 0.001f)
        assertEquals(1f, blueShare(3, 0)!!, 0.001f)
        assertEquals(0f, blueShare(0, 2)!!, 0.001f)
    }

    @Test
    fun `there is no split when neither team has anything`() {
        assertNull(blueShare(0, 0))
    }

    @Test
    fun `the state of the game says each team's kills`() {
        assertEquals("Live, GEN 1 kill, BLG 4 kills", gameStateDescription(game(false, 1, 4), "GEN", "BLG"))
        assertEquals("Final, GEN 19 kills, BLG 4 kills", gameStateDescription(game(true, 19, 4), "GEN", "BLG"))
    }

    @Test
    fun `gold alone does not change what is announced`() {
        assertEquals(
            gameStateDescription(game(false, 1, 4, gold = 1000), "GEN", "BLG"),
            gameStateDescription(game(false, 1, 4, gold = 9000), "GEN", "BLG"),
        )
    }

    private val details = PlayerDetails(
        itemIds = emptyList(), primaryStyleId = 0, secondaryStyleId = 0, keystoneId = null,
        damageShare = 0.14, killParticipation = 0.72, totalGold = 10880, wardsPlaced = 14, wardsDestroyed = 9,
    )
    private val player = PlayerStats(1, "GEN Kiin", "KSante", kills = 2, deaths = 1, assists = 13, creepScore = 295, level = 20, details = details)

    @Test
    fun `a player is read as one sentence`() {
        assertEquals("GEN Kiin, KSante, level 20, 2 kills, 1 death, 13 assists, 295 creep score", playerDescription(player, ScoreboardView.ITEMS))
    }

    @Test
    fun `the stats view adds the player's stats, or that they are unavailable`() {
        assertEquals(
            "GEN Kiin, KSante, level 20, 2 kills, 1 death, 13 assists, 295 creep score, 10.9k gold, 72% kill participation, 14% of damage, 14 wards placed, 9 destroyed",
            playerDescription(player, ScoreboardView.STATS),
        )
        assertEquals(
            "GEN Kiin, KSante, level 20, 2 kills, 1 death, 13 assists, 295 creep score, details unavailable",
            playerDescription(player.copy(details = null), ScoreboardView.STATS),
        )
    }

    @Test
    fun `the gold chart says who leads at the end`() {
        fun points(last: Int) = listOf(GoldPoint(Duration.ZERO, 0), GoldPoint(Duration.ofMinutes(38), last))

        assertEquals("Gold difference over the game. GEN leads by 14.1k at 38 minutes", goldChartDescription(points(14100), "GEN", "BLG"))
        assertEquals("Gold difference over the game. BLG leads by 500 at 38 minutes", goldChartDescription(points(-500), "GEN", "BLG"))
        assertEquals("Gold difference over the game. Even at 38 minutes", goldChartDescription(points(0), "GEN", "BLG"))
    }
}
