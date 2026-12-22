package com.example.lolsito.feature.teams.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lolsito.core.model.League
import com.example.lolsito.core.preferences.FavoriteTeam
import com.example.lolsito.core.ui.AppCard
import com.example.lolsito.core.ui.DropdownPicker
import com.example.lolsito.core.ui.InlineError
import com.example.lolsito.core.ui.ListEndPadding
import com.example.lolsito.core.ui.LoadStatus
import com.example.lolsito.core.ui.LoadStatusView
import com.example.lolsito.core.ui.MessageView
import com.example.lolsito.core.ui.RowChevron
import com.example.lolsito.core.ui.SearchField
import com.example.lolsito.core.ui.SearchIcon
import com.example.lolsito.core.ui.SectionTitle
import com.example.lolsito.core.ui.Shapes
import com.example.lolsito.core.ui.SkeletonBlock
import com.example.lolsito.core.ui.SkeletonScreen
import com.example.lolsito.core.ui.Spacing
import com.example.lolsito.core.ui.TeamLogo
import com.example.lolsito.core.ui.refreshActionFor
import com.example.lolsito.core.ui.rememberActionFeedback
import com.example.lolsito.core.ui.rememberTeamAccent
import com.example.lolsito.feature.schedule.ui.FavoriteStar
import com.example.lolsito.feature.teams.domain.PlayerHit
import com.example.lolsito.feature.teams.domain.TeamSearchResults
import com.example.lolsito.feature.teams.domain.TeamSummary
import com.example.lolsito.ui.theme.LabelText
import com.example.lolsito.ui.theme.LolSitoTheme

/**
 * Container: wires the ViewModel to the stateless [TeamsContent]. [onTeamClick] receives the team id and the
 * selected league id; [onFavoriteClick] only the team id, since a favorite belongs to no selected league.
 */
@Composable
fun TeamsScreen(
    viewModel: TeamsViewModel,
    onTeamClick: (teamId: String, leagueId: String) -> Unit,
    onFavoriteClick: (teamId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Favorites are starred in a team's profile: read them again whenever this tab comes back.
    // System notifications are turned on and off outside the app: check them again as well.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshFavorites()
        viewModel.refreshNotificationsNotice()
    }
    val context = LocalContext.current
    val feedback = rememberActionFeedback()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onNotificationPermissionResult(granted)
        // Denied keeps the bell off, and the notice next to it says why.
        if (granted) feedback.toggled(true, REMINDERS_ON_MESSAGE)
    }
    val onToggleReminders = {
        when {
            state.remindersEnabled -> {
                viewModel.disableReminders()
                feedback.toggled(false, "Match reminders off")
            }
            // Android 13+ needs the permission to notify; the system asks only when it is not granted yet.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> {
                viewModel.enableReminders()
                feedback.toggled(true, REMINDERS_ON_MESSAGE)
            }
        }
    }
    TeamsContent(
        state = state,
        onSelectLeague = viewModel::selectLeague,
        onRetry = viewModel::retry,
        onRetryLeagues = viewModel::retryLeagues,
        onTeamClick = { teamId -> onTeamClick(teamId, state.selectedLeagueId) },
        onFavoriteClick = onFavoriteClick,
        onToggleReminders = onToggleReminders,
        onQueryChange = viewModel::onQueryChange,
        onRetrySearch = viewModel::retrySearch,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
    // Going back while searching clears the search first.
    BackHandler(enabled = state.isSearching) { viewModel.clearQuery() }
}

private const val REMINDERS_ON_MESSAGE = "Match reminders on for your favorites"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsContent(
    state: TeamsUiState,
    onSelectLeague: (String) -> Unit,
    onRetry: () -> Unit,
    onRetryLeagues: () -> Unit,
    onTeamClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFavoriteClick: (String) -> Unit = {},
    onToggleReminders: () -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onRetrySearch: () -> Unit = {},
    /** Pull to refresh on the teams of the league. */
    onRefresh: () -> Unit = {},
) {
    Column(modifier.fillMaxSize()) {
        SearchField(
            value = state.query,
            onValueChange = onQueryChange,
            onClear = { onQueryChange("") },
            placeholder = "Search teams and players",
            modifier = Modifier.padding(horizontal = Spacing.Screen, vertical = 8.dp),
        )
        if (state.isSearching) {
            // A result belongs to no selected league, so it opens like a favorite: by team id only.
            SearchResultsView(state, onRetrySearch, onResultClick = onFavoriteClick)
            return@Column
        }
        if (state.favorites.isNotEmpty()) {
            FavoritesRow(state.favorites, state.remindersEnabled, state.remindersNotice, onFavoriteClick, onToggleReminders)
        }
        DropdownPicker(
            label = state.selectedLeagueName,
            items = state.leagues,
            itemLabel = { league -> league.name },
            onSelect = { league -> onSelectLeague(league.id) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Screen, vertical = 8.dp),
            imageUrl = state.leagues.firstOrNull { it.id == state.selectedLeagueId }?.imageUrl,
            itemImageUrl = { league -> league.imageUrl },
            title = "League",
            isSelected = { league -> league.id == state.selectedLeagueId },
        )
        if (state.leaguesStatus is LoadStatus.Error) {
            InlineError("Couldn't load leagues", onRetryLeagues)
        }
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = refreshActionFor(state.status, onRetry, onRefresh),
            modifier = Modifier.fillMaxSize(),
        ) {
            LoadStatusView(
                state.status,
                "No teams for this league right now",
                onRetry,
                emptyHint = "Pick another league above.",
                loading = { TeamListSkeleton() },
            ) {
                val favoriteIds = remember(state.favorites) { state.favorites.mapTo(HashSet()) { it.id } }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = ListEndPadding) {
                    items(state.teams, key = { it.id }) { team ->
                        TeamRow(team.imageUrl, team.name, team.code, favorite = team.id in favoriteIds, onClick = { onTeamClick(team.id) })
                    }
                }
            }
        }
    }
}

/** What replaces the tab's content while the user searches: the team list loading, failing, or the results. */
@Composable
private fun SearchResultsView(state: TeamsUiState, onRetry: () -> Unit, onResultClick: (String) -> Unit) {
    LoadStatusView(state.searchStatus, "", onRetry, loading = { TeamListSkeleton() }) {
        val results = state.searchResults
        when {
            state.queryTooShort -> MessageView("Type at least 2 characters", icon = SearchIcon)
            results.isEmpty -> MessageView("No teams or players found", hint = "Check the spelling or try a team code.", icon = SearchIcon)
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = ListEndPadding) {
                if (results.teams.isNotEmpty()) {
                    item(key = "teams-title") { SectionTitle("Teams") }
                    items(results.teams, key = { "team-${it.id}" }) { team ->
                        TeamRow(
                            team.imageUrl,
                            team.name,
                            // Its code and home league.
                            caption = listOfNotNull(team.code, team.homeLeagueName).joinToString(" · "),
                            favorite = state.favorites.any { it.id == team.id },
                            onClick = { onResultClick(team.id) },
                        )
                    }
                }
                if (results.players.isNotEmpty()) {
                    item(key = "players-title") { SectionTitle("Players") }
                    items(results.players, key = { "player-${it.team.id}-${it.player.id ?: it.player.summonerName}" }) { hit ->
                        SearchPlayerRow(hit, onClick = { onResultClick(hit.team.id) })
                    }
                }
            }
        }
    }
}

/** A player result: summoner name, real name and role, and the team's code and logo at the end. */
@Composable
private fun SearchPlayerRow(hit: PlayerHit, onClick: () -> Unit) {
    val player = hit.player
    val realName = listOfNotNull(player.firstName, player.lastName).joinToString(" ")
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Screen, vertical = Spacing.CardGap / 2),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(player.summonerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(realName, player.role.label).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(hit.team.code, style = LabelText.Number, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            TeamLogo(hit.team.imageUrl, contentDescription = null, size = 32.dp)
            RowChevron()
        }
    }
}

/**
 * The favorites above the league picker, one compact card each, outlined in the team's color; tapping
 * one opens its profile. The bell next to the title turns the start-of-match reminders for all of them on
 * and off; [remindersNotice] (why it could not be turned on, or that the system does not allow
 * notifications) shows under the title.
 */
@Composable
private fun FavoritesRow(
    favorites: List<FavoriteTeam>,
    remindersEnabled: Boolean,
    remindersNotice: String?,
    onClick: (String) -> Unit,
    onToggleReminders: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = Spacing.Screen, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Styled like the shared SectionTitle, which cannot share a row with the bell.
            Text(
                "Favorites",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            RemindersBell(remindersEnabled, onToggleReminders)
        }
        if (remindersNotice != null) {
            Text(
                remindersNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = Spacing.Screen),
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = Spacing.Screen, vertical = 8.dp),
        ) {
            items(favorites, key = { it.id }) { team -> FavoriteChip(team, onClick = { onClick(team.id) }) }
        }
    }
}

/** One favorite: logo and code on a card whose border is the team's color, once it is known. */
@Composable
private fun FavoriteChip(team: FavoriteTeam, onClick: () -> Unit) {
    val accent = rememberTeamAccent(team.imageUrl)
    Row(
        Modifier
            .clip(Shapes.Card)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, accent, Shapes.Card)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = team.name }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamLogo(team.imageUrl, contentDescription = null, size = 28.dp)
        Spacer(Modifier.width(8.dp))
        Text(team.code, style = LabelText.TeamCode, maxLines = 1)
    }
}

/** Bell next to the favorites: filled means start-of-match reminders are on. */
@Composable
private fun RemindersBell(enabled: Boolean, onToggle: () -> Unit) {
    IconToggleButton(
        checked = enabled,
        onCheckedChange = { onToggle() },
        modifier = Modifier.semantics { contentDescription = "Match reminders for favorites" },
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContentColor = MaterialTheme.colorScheme.inversePrimary,
        ),
    ) {
        Icon(imageVector = if (enabled) BellIcon else BellOutlineIcon, contentDescription = null)
    }
}

/** The card of one team: logo, name with a star when it is a [favorite], and the [caption] under it. */
@Composable
private fun TeamRow(imageUrl: String?, name: String, caption: String, favorite: Boolean, onClick: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Screen, vertical = Spacing.CardGap / 2),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(imageUrl, contentDescription = null, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (favorite) {
                        Spacer(Modifier.width(6.dp))
                        FavoriteStar()
                    }
                }
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RowChevron()
        }
    }
}

/** The team list while it loads: the silhouette of [rows] team cards. */
@Composable
private fun TeamListSkeleton(rows: Int = 8) {
    SkeletonScreen {
        Column {
            repeat(rows) {
                AppCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.Screen, vertical = Spacing.CardGap / 2)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonBlock(Modifier.size(36.dp), CircleShape)
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SkeletonBlock(Modifier.size(width = 140.dp, height = 18.dp))
                            SkeletonBlock(Modifier.size(width = 44.dp, height = 12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TeamsContentPreview() {
    LolSitoTheme {
        TeamsContent(
            state = TeamsUiState(
                leagues = listOf(League("lck", "lck", "LCK", "KOREA", null)),
                leaguesStatus = LoadStatus.Content,
                selectedLeagueId = "lck",
                status = LoadStatus.Content,
                teams = listOf(TeamSummary("1", "Gen.G Esports", "GEN", null), TeamSummary("2", "T1", "T1", null)),
                favorites = listOf(FavoriteTeam("2", "t1", "T1", "T1", null)),
                remindersEnabled = true,
            ),
            onSelectLeague = {},
            onRetry = {},
            onRetryLeagues = {},
            onTeamClick = {},
        )
    }
}
