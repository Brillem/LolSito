package com.example.lolsito.feature.standings.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.lolsito.core.ui.rememberTeamAccent
import com.example.lolsito.feature.schedule.ui.FavoriteStar
import com.example.lolsito.ui.theme.LabelText

/**
 * A bracket drawn from its official layout: one column per API column, each cell under its official title,
 * each match a card, and a line from every match to the match its winner plays next. Drops to a lower
 * bracket get no line, unless the followed team made it. [BracketBar] goes over it to move between rounds and pick the
 * team to follow; dragging the tree sideways moves between rounds too.
 */
@Composable
internal fun BracketView(
    row: StandingsRow.BracketRow,
    state: BracketState,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    noSpoilers: Boolean = false,
    /** Names of the starred teams: a card draws a star next to a team with one of them. */
    favoriteNames: List<String> = emptyList(),
) {
    Column(modifier.fillMaxWidth()) {
        BracketColumns(state, row.lines, onMatchClick, noSpoilers, favoriteNames, Modifier.padding(top = 8.dp))
        if (state.resultsHidden) HiddenTeamsNote()
    }
}

/**
 * Swiss stage: one column per round, scrolling horizontally from round to round, with [SwissBar] over it. Inside a round the matches sit under the record
 * their teams had going in; with [noSpoilers] on, the round lists its matches without records.
 */
@Composable
internal fun SwissView(
    row: StandingsRow.SwissRow,
    rounds: RoundsState,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    noSpoilers: Boolean = false,
    favoriteNames: List<String> = emptyList(),
) {
    val size = bracketSize()
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rounds.scroll, flingBehavior = rememberSnapFlingBehavior(rounds.snapping))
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
    // Grows with the font size only as much as the cards widen, or it would not fit over them.
    val shrink = (MAX_WIDTH_SCALE / LocalDensity.current.fontScale).coerceAtMost(1f)
    Text(
        text.uppercase(),
        style = LabelText.Overline.copy(letterSpacing = 0.2.sp, fontSize = LabelText.Overline.fontSize * shrink),
        color = MaterialTheme.colorScheme.inversePrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.height(size.titleHeight).semantics { heading() },
    )
}

/**
 * Columns of match cards placed by [placeBracket], with the cell titles above their cards and the lines
 * behind them. A line leaves a card on its right, runs level to the gap just before the target's column,
 * turns there and enters the target card from its left. While a team is followed, its cards are outlined and joined
 * in its color, dashed where a loss dropped it to the lower bracket, and the rest steps back.
 */
@Composable
private fun BracketColumns(
    state: BracketState,
    lines: List<BracketLine>,
    onMatchClick: (String) -> Unit,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
    modifier: Modifier = Modifier,
) {
    val columns = state.columns
    val size = bracketSize()
    val slot = size.cardHeight + CARD_GAP
    val step = size.step
    val titleSpace = size.titleHeight / slot
    val placement = remember(columns, lines, titleSpace) { placeBracket(columns, lines, titleSpace) }
    val following = state.followed != null
    val path = state.path
    val pathKeys = remember(path) { path.mapTo(HashSet()) { it.match.key } }
    val currentKey = path.getOrNull(state.step)?.match?.key
    val accent = rememberTeamAccent(state.followed?.imageUrl)
    val lineColor = if (following) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline
    Box(
        modifier
            .fillMaxWidth()
            .horizontalScroll(state.rounds.scroll, flingBehavior = rememberSnapFlingBehavior(state.rounds.snapping))
            .padding(horizontal = Spacing.Screen, vertical = 8.dp),
    ) {
        Box(Modifier.size(size.width(columns.size), slot * placement.height)) {
            Canvas(Modifier.matchParentSize()) {
                fun wire(from: CardPlacement, to: CardPlacement, color: Color, width: Dp, drop: Boolean = false) {
                    val startX = (step * from.column + size.cardWidth).toPx()
                    val startY = (slot * from.top + size.cardHeight / 2).toPx()
                    val turnX = (step * to.column - CONNECTOR_WIDTH / 2).toPx()
                    val endX = (step * to.column).toPx()
                    val endY = (slot * to.top + size.cardHeight / 2).toPx()
                    val line = Path().apply {
                        moveTo(startX, startY)
                        if (drop && to.column - from.column > 1) {
                            // Over the cards of the rounds it skips: down next to its own card, then above the target's title.
                            val laneX = startX + (CONNECTOR_WIDTH / 2).toPx()
                            val laneY = (slot * to.top - size.titleHeight - CARD_GAP / 2).toPx()
                            lineTo(laneX, startY)
                            lineTo(laneX, laneY)
                            lineTo(turnX, laneY)
                        } else {
                            lineTo(turnX, startY)
                        }
                        lineTo(turnX, endY)
                        lineTo(endX, endY)
                    }
                    val dashes = if (drop) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null
                    drawPath(line, color, style = Stroke(width.toPx(), pathEffect = dashes))
                }
                lines.forEach { line ->
                    val from = placement.cards[line.fromKey] ?: return@forEach
                    val to = placement.cards[line.toKey] ?: return@forEach
                    if (from.column < to.column) wire(from, to, lineColor, 1.dp)
                }
                path.zipWithNext { match, next ->
                    val from = placement.cards[match.match.key] ?: return@zipWithNext
                    val to = placement.cards[next.match.key] ?: return@zipWithNext
                    if (from.column < to.column) wire(from, to, accent, 2.dp, drop = match.won == false)
                }
            }
            placement.titles.forEach { title ->
                ColumnTitle(title.name, size, Modifier.offset(x = step * title.column, y = slot * title.top).width(size.cardWidth))
            }
            columns.forEach { column ->
                column.cells.forEach { cell ->
                    cell.matches.forEach { match ->
                        val card = placement.cards[match.key] ?: return@forEach
                        val onPath = match.key in pathKeys
                        val current = match.key == currentKey
                        val alpha by animateFloatAsState(if (following && !onPath) OFF_PATH_ALPHA else 1f, label = "bracketCardAlpha")
                        BracketMatchCard(
                            match,
                            size,
                            onClick = { onMatchClick(match.sectionMatch.match.id) },
                            noSpoilers = noSpoilers,
                            favoriteNames = favoriteNames,
                            modifier = Modifier
                                .offset(x = step * card.column, y = slot * card.top)
                                .then(if (current) Modifier.bringIntoViewRequester(state.stepCard) else Modifier)
                                .alpha(alpha),
                            border = if (onPath) BorderStroke(if (current) 2.dp else 1.dp, accent) else null,
                            raised = current,
                        )
                    }
                }
            }
        }
    }
}

/** How far the matches of other teams step back while one is followed. */
private const val OFF_PATH_ALPHA = 0.35f

/** Undecided (TBD) matches are not clickable: see [StandingsRow.MatchRow.isNavigable]. */
@Composable
private fun BracketMatchCard(
    row: StandingsRow.MatchRow,
    size: BracketSize,
    onClick: () -> Unit,
    noSpoilers: Boolean,
    favoriteNames: List<String>,
    modifier: Modifier,
    /** The outline of a followed team's match; without it only a live match has one. */
    border: BorderStroke? = null,
    /** On a lighter surface: the followed team's match in sight. */
    raised: Boolean = false,
) {
    val teams = row.sectionMatch.match.teams
    val result = row.displayedResult(noSpoilers)
    val description = row.description(noSpoilers, favoriteNames)
    AppCard(
        modifier = modifier.size(size.cardWidth, size.cardHeight),
        onClick = if (row.isNavigable) onClick else null,
        contentPadding = PaddingValues(horizontal = 10.dp),
        border = border ?: if (row.isLive) liveBorder() else null,
        containerColor = if (raised) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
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
internal data class BracketSize(val cardWidth: Dp, val cardHeight: Dp, val titleHeight: Dp) {
    /** From the left of one column to the left of the next. */
    val step: Dp get() = cardWidth + CONNECTOR_WIDTH

    fun width(columns: Int): Dp = if (columns == 0) 0.dp else step * columns - CONNECTOR_WIDTH
}

/** Grows with the user's font size, so two teams always fit in a card; the width grows less, since it is what scrolls. */
@Composable
internal fun bracketSize(): BracketSize {
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            BracketSize(
                cardWidth = CARD_WIDTH * fontScale.coerceIn(1f, MAX_WIDTH_SCALE),
                cardHeight = LabelText.Number.lineHeight.toDp().coerceAtLeast(20.dp) * 2 + CARD_EXTRA_HEIGHT,
                titleHeight = LabelText.Overline.lineHeight.toDp().coerceAtLeast(18.dp) + 8.dp,
            )
        }
    }
}

private val CARD_WIDTH = 156.dp
private const val MAX_WIDTH_SCALE = 1.5f

/** What a card adds to its two lines of text: the padding above and below them, and the divider between. */
private val CARD_EXTRA_HEIGHT = 28.dp
private val CARD_GAP = 12.dp
private val CONNECTOR_WIDTH = 24.dp
