package com.example.lolsito.feature.standings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.lolsito.core.ui.AppCard
import com.example.lolsito.core.ui.ChevronRightIcon
import com.example.lolsito.core.ui.CloseIcon
import com.example.lolsito.core.ui.Shapes
import com.example.lolsito.core.ui.Spacing
import com.example.lolsito.feature.schedule.domain.isFavoriteIn
import com.example.lolsito.feature.schedule.ui.EyeOffIcon
import kotlinx.coroutines.launch

/**
 * Over a bracket: the chip that picks the team to follow, then a tab per round. A tab brings its round to the middle,
 * and the selected one keeps up with the tree when that is dragged instead. It stays at the top of the list.
 */
@Composable
internal fun BracketBar(state: BracketState, favoriteNames: List<String>, modifier: Modifier = Modifier) {
    if (state.teams.isEmpty() && !state.rounds.isScrollable) return
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    RoundsBarRow(modifier) {
        if (state.teams.isNotEmpty()) {
            TeamFilterChip(state.followed, noneLabel = "Follow", onClick = { sheetOpen = true })
            Spacer(Modifier.width(8.dp))
        }
        if (state.rounds.isScrollable) RoundTabs(state.rounds, Modifier.weight(1f))
    }
    if (sheetOpen) {
        TeamPickerSheet(
            title = "Follow a team",
            noneLabel = "No team",
            teams = state.teams,
            isFavorite = { it.isFavoriteIn(favoriteNames) },
            selected = state.followed,
            onSelect = { team -> scope.launch { state.follow(team) } },
            onDismiss = { sheetOpen = false },
        )
    }
}

/** The same tabs over a Swiss stage. */
@Composable
internal fun SwissBar(rounds: RoundsState, modifier: Modifier = Modifier) {
    if (rounds.isScrollable) RoundsBarRow(modifier) { RoundTabs(rounds, Modifier.weight(1f)) }
}

/** Opaque, since the cards scroll under it, and closed by a hairline. */
@Composable
private fun RoundsBarRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val hairline = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind { drawLine(hairline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx()) }
            .padding(start = Spacing.Screen),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RoundTabs(state: RoundsState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val lefts = remember(state.labels) { mutableStateMapOf<Int, Int>() }
    // Leaves some of the round before in sight, so it is clear that there is one.
    val lead = with(LocalDensity.current) { 56.dp.roundToPx() }
    val left = lefts[state.round]
    LaunchedEffect(left) { if (left != null) scroll.animateScrollTo((left - lead).coerceAtLeast(0)) }
    val accent = MaterialTheme.colorScheme.primary
    Row(modifier.horizontalScroll(scroll).selectableGroup()) {
        state.labels.forEachIndexed { index, label ->
            val selected = index == state.round
            Box(
                Modifier
                    .onPlaced { lefts[index] = it.positionInParent().x.toInt() }
                    .selectable(selected = selected, role = Role.Tab, onClick = { scope.launch { state.goTo(index) } })
                    .drawBehind {
                        if (selected) {
                            val line = 3.dp.toPx()
                            drawRect(accent, Offset(0f, size.height - line), Size(size.width, line))
                        }
                    }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Floats over the bracket while a team is followed: the round and result of the match in sight, the arrows to its
 * previous and next match, and the cross that brings the whole bracket back.
 */
@Composable
internal fun FollowBar(state: BracketState, modifier: Modifier = Modifier) {
    val step = state.path.getOrNull(state.step) ?: return
    val scope = rememberCoroutineScope()
    Row(
        modifier
            .fillMaxWidth()
            .onSizeChanged { state.places.barHeight = it.height }
            .padding(horizontal = Spacing.Screen, vertical = 8.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, Shapes.Card)
            .heightIn(min = 64.dp)
            .padding(start = Spacing.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
                // Each arrow says where it led.
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(step.round, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stepSummary(state.path, state.step),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { scope.launch { state.goToStep(state.step - 1) } }, enabled = state.step > 0) {
            Icon(ChevronRightIcon, contentDescription = "Previous match", modifier = Modifier.rotate(180f))
        }
        IconButton(onClick = { scope.launch { state.goToStep(state.step + 1) } }, enabled = state.step < state.path.lastIndex) {
            Icon(ChevronRightIcon, contentDescription = "Next match")
        }
        IconButton(onClick = { scope.launch { state.follow(null) } }) {
            Icon(
                CloseIcon,
                contentDescription = "Stop following",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Under a bracket that no-spoilers mode leaves without some of its teams: why they are missing. */
@Composable
internal fun HiddenTeamsNote(modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth().padding(horizontal = Spacing.Screen, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(EyeOffIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(
                "Results are hidden, so later rounds do not show who got there.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
