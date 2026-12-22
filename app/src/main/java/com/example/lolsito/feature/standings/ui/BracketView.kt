package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lolsito.core.model.Team
import com.example.lolsito.core.model.TeamEmphasis
import com.example.lolsito.core.ui.AppCard
import com.example.lolsito.core.ui.LOSER_ALPHA
import com.example.lolsito.core.ui.LiveBadge
import com.example.lolsito.core.ui.Shapes
import com.example.lolsito.core.ui.Spacing
import com.example.lolsito.core.ui.TeamLogo
import com.example.lolsito.core.ui.liveBorder
import com.example.lolsito.feature.schedule.ui.FavoriteStar
import com.example.lolsito.ui.theme.LabelText

/**
 * A bracket drawn from its official layout: one column per API column, each cell under its official title,
 * each match a card, and a line from every match to the match its winner plays next. Drops to a lower
 * bracket get no line; the cell titles tell them apart. Scrolls horizontally when it does not fit.
 */
@Composable
fun BracketView(
    row: StandingsRow.BracketRow,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    noSpoilers: Boolean = false,
    /** Names of the starred teams: a card draws a star next to a team with one of them. */
    favoriteNames: List<String> = emptyList(),
) {
    BracketColumns(row.columns, row.lines, onMatchClick, noSpoilers, favoriteNames, modifier)
}

/**
 * Swiss stage: one column per round, scrolling horizontally. Inside a round the matches sit under the record
 * their teams had going in; with [noSpoilers] on, the round lists its matches without records.
 */
@Composable
fun SwissView(
    row: StandingsRow.SwissRow,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    noSpoilers: Boolean = false,
    favoriteNames: List<String> = emptyList(),
) {
    val size = bracketSize()
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.Screen, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(CONNECTOR_WIDTH),
    ) {
        row.rounds.forEach { round ->
            Column(Modifier.width(size.cardWidth), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                ColumnTitle(round.name, size)
                round.displayedGroups(noSpoilers).forEach { group ->
                    if (group.record != null) {
                        Text(
                            group.record,
                            style = LabelText.Overline,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, Shapes.Badge)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .semantics { heading() },
                        )
                    }
                    group.matches.forEach { match ->
                        BracketMatchCard(
                            match,
                            size,
                            onClick = { onMatchClick(match.sectionMatch.match.id) },
                            noSpoilers = noSpoilers,
                            favoriteNames = favoriteNames,
                            modifier = Modifier,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The title of a bracket cell or Swiss round: small capitals in the accent color, on one line, set tighter than other
 * labels so "Upper Bracket - Round 2" fits over its cards.
 */
@Composable
private fun ColumnTitle(text: String, size: BracketSize, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = LabelText.Overline.copy(letterSpacing = 0.2.sp),
        color = MaterialTheme.colorScheme.inversePrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.height(size.titleHeight).semantics { heading() },
    )
}

/**
 * Columns of match cards placed by [placeBracket], with the cell titles above their cards and the lines
 * behind them. A line leaves a card on its right, runs level to the gap just before the target's column,
 * turns there and enters the target card from its left.
 */
@Composable
private fun BracketColumns(
    columns: List<BracketColumn>,
    lines: List<BracketLine>,
    onMatchClick: (String) -> Unit,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
    modifier: Modifier = Modifier,
) {
    val size = bracketSize()
    val slot = size.cardHeight + CARD_GAP
    val step = size.cardWidth + CONNECTOR_WIDTH
    val titleSpace = size.titleHeight / slot
    val placement = remember(columns, lines, titleSpace) { placeBracket(columns, lines, titleSpace) }
    val width = if (columns.isEmpty()) 0.dp else step * columns.size - CONNECTOR_WIDTH
    val lineColor = MaterialTheme.colorScheme.outline
    Box(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.Screen, vertical = 8.dp),
    ) {
        Box(Modifier.size(width, slot * placement.height)) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = 1.dp.toPx()
                lines.forEach { line ->
                    val from = placement.cards[line.fromKey] ?: return@forEach
                    val to = placement.cards[line.toKey] ?: return@forEach
                    if (from.column >= to.column) return@forEach
                    val start = Offset((step * from.column + size.cardWidth).toPx(), (slot * from.top + size.cardHeight / 2).toPx())
                    val turnX = (step * to.column - CONNECTOR_WIDTH / 2).toPx()
                    val end = Offset((step * to.column).toPx(), (slot * to.top + size.cardHeight / 2).toPx())
                    drawLine(lineColor, start, Offset(turnX, start.y), stroke)
                    drawLine(lineColor, Offset(turnX, start.y), Offset(turnX, end.y), stroke)
                    drawLine(lineColor, Offset(turnX, end.y), end, stroke)
                }
            }
            placement.titles.forEach { title ->
                ColumnTitle(title.name, size, Modifier.offset(x = step * title.column, y = slot * title.top).width(size.cardWidth))
            }
            columns.forEach { column ->
                column.cells.forEach { cell ->
                    cell.matches.forEach { match ->
                        val card = placement.cards[match.key] ?: return@forEach
                        BracketMatchCard(
                            match,
                            size,
                            onClick = { onMatchClick(match.sectionMatch.match.id) },
                            noSpoilers = noSpoilers,
                            favoriteNames = favoriteNames,
                            modifier = Modifier.offset(x = step * card.column, y = slot * card.top),
                        )
                    }
                }
            }
        }
    }
}

/** Undecided (TBD) matches are not clickable: see [StandingsRow.MatchRow.isNavigable]. */
@Composable
private fun BracketMatchCard(
    row: StandingsRow.MatchRow,
    size: BracketSize,
    onClick: () -> Unit,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
    modifier: Modifier,
) {
    val teams = row.sectionMatch.match.teams
    val result = row.displayedResult(noSpoilers)
    val description = row.description(noSpoilers, favoriteNames)
    AppCard(
        modifier = modifier.size(size.cardWidth, size.cardHeight),
        onClick = if (row.isNavigable) onClick else null,
        contentPadding = PaddingValues(horizontal = 10.dp),
        border = if (row.isLive) liveBorder() else null,
    ) {
        Row(
            Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row.hasBothTeams) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    BracketTeamLine(teams[0], result.emphasisFor(0), row.displayedGameWins(0, noSpoilers), row.isFavorite(0, favoriteNames))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    BracketTeamLine(teams[1], result.emphasisFor(1), row.displayedGameWins(1, noSpoilers), row.isFavorite(1, favoriteNames))
                }
            } else {
                Text("TBD", style = LabelText.Number, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // A live match shows no score, so the badge takes the room the game wins would use.
            if (row.isLive) {
                Spacer(Modifier.width(6.dp))
                LiveBadge()
            }
        }
    }
}

@Composable
private fun BracketTeamLine(team: Team, emphasis: TeamEmphasis, gameWins: String?, favorite: Boolean) {
    val weight = if (emphasis == TeamEmphasis.WINNER) FontWeight.Bold else FontWeight.Medium
    Row(
        Modifier.fillMaxWidth().alpha(if (emphasis == TeamEmphasis.LOSER) LOSER_ALPHA else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamLogo(team.imageUrl, contentDescription = null, size = 20.dp)
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                team.code,
                style = LabelText.Number,
                fontWeight = weight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (favorite) {
                Spacer(Modifier.width(4.dp))
                FavoriteStar(contentDescription = null)
            }
        }
        if (gameWins != null) {
            Text(gameWins, style = LabelText.Number, fontWeight = weight)
        }
    }
}

/** The size of the cards and titles of a bracket, which its layout needs before anything is measured. */
private data class BracketSize(val cardWidth: Dp, val cardHeight: Dp, val titleHeight: Dp)

/** Grows with the user's font size, so two teams always fit in a card; the width grows less, since it is what scrolls. */
@Composable
private fun bracketSize(): BracketSize {
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            BracketSize(
                cardWidth = CARD_WIDTH * fontScale.coerceIn(1f, 1.5f),
                cardHeight = LabelText.Number.lineHeight.toDp().coerceAtLeast(20.dp) * 2 + CARD_EXTRA_HEIGHT,
                titleHeight = LabelText.Overline.lineHeight.toDp().coerceAtLeast(18.dp) + 8.dp,
            )
        }
    }
}

private val CARD_WIDTH = 156.dp

/** What a card adds to its two lines of text: the padding above and below them, and the divider between. */
private val CARD_EXTRA_HEIGHT = 28.dp
private val CARD_GAP = 12.dp
private val CONNECTOR_WIDTH = 24.dp
