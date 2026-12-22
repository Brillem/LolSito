package com.example.lolsito.feature.game.ui

import com.example.lolsito.feature.game.domain.GameStats
import com.example.lolsito.feature.game.domain.GoldPoint
import com.example.lolsito.feature.game.domain.PlayerStats
import kotlin.math.abs

/** The blue side's part of what both teams have, 0 to 1; null when neither has any. */
fun blueShare(blue: Int, red: Int): Float? {
    val total = blue + red
    return if (total <= 0) null else blue / total.toFloat()
}

/**
 * "Live, GEN 1 kill, BLG 4 kills": read with the state of the game and announced when it changes while the game is
 * being played. Only kills count: gold changes with every refresh, which would talk over everything else.
 */
fun gameStateDescription(stats: GameStats, blueLabel: String, redLabel: String): String = listOf(
    if (stats.isFinished) "Final" else "Live",
    "$blueLabel ${count(stats.blueTeam.kills, "kill")}",
    "$redLabel ${count(stats.redTeam.kills, "kill")}",
).joinToString(", ")

/** One player of the scoreboard in one sentence; the stats [view] adds its numbers. Items have no names to say. */
fun playerDescription(player: PlayerStats, view: ScoreboardView): String = buildList {
    add(player.summonerName)
    if (player.championId.isNotBlank()) add(player.championId)
    add("level ${player.level}")
    add(count(player.kills, "kill"))
    add(count(player.deaths, "death"))
    add(count(player.assists, "assist"))
    add("${player.creepScore} creep score")
    val details = player.details
    if (details == null) {
        add("details unavailable")
    } else if (view == ScoreboardView.STATS) {
        add("${formatGold(details.totalGold)} gold")
        add("${formatPercent(details.killParticipation)} kill participation")
        add("${formatPercent(details.damageShare)} of damage")
        add("${details.wardsPlaced} wards placed")
        add("${details.wardsDestroyed} destroyed")
    }
}.joinToString(", ")

/** Who leads at the last of the [points], and by how much. */
fun goldChartDescription(points: List<GoldPoint>, blueLabel: String, redLabel: String): String {
    val last = points.last()
    val lead = when {
        last.difference == 0 -> "Even"
        else -> "${if (last.difference > 0) blueLabel else redLabel} leads by ${formatGold(abs(last.difference))}"
    }
    return "Gold difference over the game. $lead at ${last.gameTime.toMinutes()} minutes"
}

private fun count(value: Int, noun: String): String = if (value == 1) "1 $noun" else "$value ${noun}s"
