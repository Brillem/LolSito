package com.example.lolsito.feature.schedule.ui

import com.example.lolsito.core.error.toUserMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lolsito.core.leagues.LeaguesRepository
import com.example.lolsito.core.model.League
import com.example.lolsito.core.model.MatchState
import com.example.lolsito.core.model.UniqueKeys
import com.example.lolsito.core.polling.LIVE_SECTION_POLL_INTERVAL
import com.example.lolsito.core.polling.pollWhile
import com.example.lolsito.core.preferences.UserPreferences
import com.example.lolsito.core.ui.LoadStatus
import com.example.lolsito.feature.schedule.domain.LiveMatchesRepository
import com.example.lolsito.feature.schedule.domain.ScheduleDay
import com.example.lolsito.feature.schedule.domain.ScheduleEvent
import com.example.lolsito.feature.schedule.domain.ScheduleRepository
import com.example.lolsito.feature.schedule.domain.buildScheduleSections
import com.example.lolsito.feature.schedule.domain.favoriteNamesOf
import com.example.lolsito.feature.schedule.domain.involvesFavorite
import com.example.lolsito.feature.schedule.domain.mergeEvents
import com.example.lolsito.feature.standings.domain.StandingsRepository
import com.example.lolsito.feature.teams.domain.InternationalLeagues
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class ScheduleUiState(
    val leagues: List<League> = emptyList(),
    val selectedLeagueIds: Set<String> = emptySet(),
    val status: LoadStatus = LoadStatus.Loading,
    /** The "Upcoming" section: unstarted matches by day, soonest first. */
    val upcomingDays: List<ScheduleDay> = emptyList(),
    /** The "Results" section: finished matches by day, most recent first. */
    val resultDays: List<ScheduleDay> = emptyList(),
    val canLoadOlder: Boolean = false,
    val canLoadNewer: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val isLoadingNewer: Boolean = false,
    /** Last failure of each paging direction, shown next to its button until that direction is retried. */
    val olderError: String? = null,
    val newerError: String? = null,
    /** Zone used to group days; the screen formats times with it so both always agree. */
    val zoneId: ZoneId = ZoneOffset.UTC,
    /**
     * The "Live now" section: live matches of the selected leagues, earliest start first; with
     * [liveOnly] the live matches of every league. Empty (section hidden) when nothing is live.
     */
    val liveEvents: List<ScheduleEvent> = emptyList(),
    /** The LIVE toggle: show only the live matches, of every league, whatever the selection. */
    val liveOnly: Boolean = false,
    /** Every match the live feed currently reports, of any league; null until it answered once. */
    val liveMatchIds: Set<String>? = null,
    /** The eye toggle: finished results are hidden (see [eventRowDisplay]). Remembered between launches. */
    val noSpoilers: Boolean = false,
    /** Names of the starred teams (see [favoriteNamesOf]); rows show a star next to a team with one of them. */
    val favoriteNames: List<String> = emptyList(),
    /** The Favorites toggle: only matches of a favorite show. Not remembered, like [liveOnly]. */
    val favoritesOnly: Boolean = false,
    /** A pull to refresh is reloading the schedule; everything shown stays as it is meanwhile. */
    val isRefreshing: Boolean = false,
    /** The "Upcoming tournaments" section: tournaments that have not started, soonest first. Empty hides it. */
    val upcomingTournaments: List<UpcomingTournament> = emptyList(),
) {
    /**
     * What to say when the Favorites toggle leaves nothing to show; null when it is off or something
     * shows. With [liveOnly] on, only the live matches count (the sections are not shown).
     */
    val favoritesEmptyMessage: String?
        get() = when {
            !favoritesOnly || liveEvents.isNotEmpty() -> null
            favoriteNames.isEmpty() -> NO_FAVORITES_MESSAGE
            liveOnly -> "No live matches of your favorites right now"
            upcomingDays.isEmpty() && resultDays.isEmpty() -> "No matches of your favorites in the loaded range"
            else -> null
        }

    /**
     * Whether the Upcoming and Results sections (with their paging buttons) can show: not while the Favorites
     * toggle is on without any favorite, since no page could ever have a match to list.
     */
    val showsSections: Boolean get() = !favoritesOnly || favoriteNames.isNotEmpty()

    /** Only one page loads at a time, so both paging buttons are disabled while one is in flight. */
    val isPaging: Boolean get() = isLoadingOlder || isLoadingNewer

    /** LazyColumn keys aligned with [liveEvents]; the prefix keeps them apart from the day list's keys. */
    val liveKeys: List<String> by lazy {
        val unique = UniqueKeys()
        liveEvents.map { unique.next("live:${it.matchId}") }
    }
}

/**
 * Loads the schedule of the selected leagues, plus a "Live now" section fed by [liveRepository].
 *
 * The screen shows three sections, see [buildScheduleSections]: live matches first, then upcoming
 * ones soonest first, then results most recent first. A live match appears only in the live section
 * and moves to the results once the feed stops reporting it. Paging, merging and the tokens work on
 * the flat chronological event list, which is split into sections whenever it or the feed changes.
 * The live feed never blocks or fails the schedule: if it fails the section is hidden (or keeps its
 * last content when refreshing) and each event's own state decides what is live. The feed covers every
 * league, so the section is the feed filtered by the current selection and needs no request when the
 * selection changes. The LIVE toggle ([toggleLiveOnly]) swaps the page for the feed's matches of all
 * leagues; it leaves the selection and the loaded schedule alone and is not remembered.
 *
 * The no-spoilers mode ([toggleNoSpoilers]) is saved the same way and restored before the first request.
 *
 * The favorite teams are read the same way, before the first request, and again on [refreshFavorites]
 * (they are marked in a team's profile, and this view model survives tab switches). The Favorites
 * toggle ([toggleFavoritesOnly]) keeps only matches of favorites within what is loaded, composes with
 * the LIVE toggle and is not remembered. Unreadable favorites count as none.
 *
 * [refresh] (pull to refresh) asks again for the first page and the live matches while everything stays on
 * screen, and replaces the loaded schedule only once the page arrives; a failure leaves it as it was. The live
 * request is the same one the polling makes, so the two never overlap, and no page loads beside a refresh.
 *
 * The "Upcoming tournaments" section is loaded by its own job once the leagues and the selection are known,
 * and again on every reload and pull to refresh, never by the poll: the tournaments of the selected leagues
 * and of the international ones that start after today ([loadUpcomingTournaments]). It never changes the
 * status or the lists, and a failure just leaves it empty.
 *
 * The first load shows the copy stored by the last launch at once, when there is one for the restored selection
 * ([showStored]), and replaces it as soon as the network answers. If that fails, the error shows as usual.
 *
 * The selection is saved in [preferences] on every
 * toggle and restored once, before the first schedule request, so a stored selection never costs a
 * request for the default one. Preferences failures are ignored: the screen works with the defaults.
 */
class ScheduleViewModel(
    private val repository: ScheduleRepository,
    private val liveRepository: LiveMatchesRepository,
    private val leaguesRepository: LeaguesRepository,
    private val preferences: UserPreferences,
    private val zoneId: ZoneId,
    private val standingsRepository: StandingsRepository,
    private val clock: Clock,
    private val defaultLeagueIds: Set<String> = setOf(DEFAULT_LEAGUE_ID),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScheduleUiState(selectedLeagueIds = defaultLeagueIds, zoneId = zoneId))
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    private var events: List<ScheduleEvent> = emptyList()
    private var olderToken: String? = null
    private var newerToken: String? = null
    private var loadJob: Job? = null
    private var pagingJob: Job? = null
    private var refreshJob: Job? = null
    private var upcomingJob: Job? = null

    /** Last live matches the feed returned, of every league. */
    private var lastLiveMatches: List<ScheduleEvent> = emptyList()
    private var lastLiveIds: Set<String>? = null
    private var liveLoading = false

    /** True once the stored no-spoilers mode was read or superseded by a user toggle. */
    private var noSpoilersRestored = false

    /** True once the stored favorites were read for the first time. */
    private var favoritesRestored = false

    /** True once the stored selection was applied or superseded (a user toggle, or nothing usable stored). */
    private var selectionRestored = false

    /** True once the leagues came from [LeaguesRepository.getLeagues]; the ones of the stored copy do not count. */
    private var leaguesLoaded = false

    /** The live request does not depend on the selection, so it starts first and runs beside the schedule. */
    init {
        loadLive()
        reload()
    }

    fun retry() {
        loadLive()
        reload()
    }

    /**
     * Pull to refresh: reloads the schedule from its first page and the live matches without clearing what is
     * shown. Like any reload it starts pagination from scratch, so pages loaded before are dropped once the fresh
     * page arrives. Only while the schedule (or its empty state) is shown and no refresh is already running; a
     * page still loading is waited for first. A failure changes nothing.
     */
    fun refresh() {
        val status = _uiState.value.status
        if (status != LoadStatus.Content && status != LoadStatus.Empty) return
        if (refreshJob?.isActive == true || loadJob?.isActive == true) return
        _uiState.update { it.copy(isRefreshing = true) }
        // Skipped by itself while a poll tick's request is in flight; that request brings the same data.
        loadLive()
        loadUpcoming()
        refreshJob = viewModelScope.launch {
            try {
                pagingJob?.join()
                val selected = _uiState.value.selectedLeagueIds
                if (selected.isNotEmpty()) {
                    val page = repository.getSchedule(selected.sorted(), pageToken = null)
                    events = mergeEvents(emptyList(), page.events)
                    olderToken = page.olderToken
                    newerToken = page.newerToken
                    _uiState.update { it.copy(olderError = null, newerError = null) }
                    publish()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The schedule stays as it was.
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    /**
     * Refreshes the "Live now" section every [LIVE_SECTION_POLL_INTERVAL]. The screen runs it only
     * while visible, so leaving the screen cancels it. The schedule itself is not reloaded; a failed
     * refresh keeps the last section.
     */
    suspend fun pollWhileVisible() {
        pollWhile(LIVE_SECTION_POLL_INTERVAL) { refreshLive() }
    }

    /** Turning it on refreshes the live matches at once; the request is skipped if one is already in flight. */
    fun toggleLiveOnly() {
        val on = !_uiState.value.liveOnly
        _uiState.update { it.copy(liveOnly = on).withSections() }
        if (on) loadLive()
    }

    /** Only filters what is loaded: no request, no saving. */
    fun toggleFavoritesOnly() {
        _uiState.update { it.copy(favoritesOnly = !it.favoritesOnly).withSections() }
    }

    /**
     * Reads the no-spoilers mode again, as the screen comes back (Settings changes it too); an unreadable or
     * missing preference keeps the current mode. Nothing is reloaded: the mode only changes what is shown.
     */
    fun refreshNoSpoilers() {
        if (!noSpoilersRestored) return // The first load reads it anyway.
        viewModelScope.launch {
            val stored = try {
                preferences.getNoSpoilers()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (stored != null) _uiState.update { if (it.noSpoilers == stored) it else it.copy(noSpoilers = stored) }
        }
    }

    /** Reads the favorites again, as the screen comes back; an unreadable preference keeps the current ones. */
    fun refreshFavorites() {
        viewModelScope.launch { readFavorites() }
    }

    private suspend fun restoreFavorites() {
        if (!favoritesRestored) readFavorites()
    }

    private suspend fun readFavorites() {
        val stored = try {
            preferences.getFavoriteTeams()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        favoritesRestored = true
        if (stored == null) return
        val names = favoriteNamesOf(stored)
        _uiState.update { if (it.favoriteNames == names) it else it.copy(favoriteNames = names).withSections() }
    }

    /** Flips the mode at once and remembers it; Standings and Match detail read it when they are shown. */
    fun toggleNoSpoilers() {
        noSpoilersRestored = true
        val on = !_uiState.value.noSpoilers
        _uiState.update { it.copy(noSpoilers = on) }
        viewModelScope.launch {
            try {
                preferences.saveNoSpoilers(on)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not remembering the mode is better than failing the toggle.
            }
        }
    }

    /** Runs before the first request, so a stored "on" never flashes results; unreadable counts as off. */
    private suspend fun restoreNoSpoilers() {
        if (noSpoilersRestored) return
        val stored = try {
            preferences.getNoSpoilers()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        // A toggle made while reading wins over the stored value.
        if (noSpoilersRestored) return
        noSpoilersRestored = true
        if (stored != null) _uiState.update { it.copy(noSpoilers = stored) }
    }

    fun toggleLeague(leagueId: String) {
        _uiState.update { state ->
            val selected = state.selectedLeagueIds
            state.copy(selectedLeagueIds = if (leagueId in selected) selected - leagueId else selected + leagueId)
                .withSections()
        }
        selectionRestored = true
        val selected = _uiState.value.selectedLeagueIds
        viewModelScope.launch {
            try {
                preferences.saveScheduleLeagueIds(selected)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not remembering the selection is better than failing the toggle.
            }
        }
        reload()
    }

    fun loadOlder() = loadPage(older = true)

    fun loadNewer() = loadPage(older = false)

    /** Tokens belong to a filter, so any reload starts pagination from scratch. */
    private fun reload() {
        loadJob?.cancel()
        pagingJob?.cancel()
        refreshJob?.cancel()
        events = emptyList()
        olderToken = null
        newerToken = null
        _uiState.update {
            it.copy(
                status = LoadStatus.Loading,
                canLoadOlder = false,
                canLoadNewer = false,
                isLoadingOlder = false,
                isLoadingNewer = false,
                olderError = null,
                newerError = null,
                isRefreshing = false,
            ).withSections()
        }
        loadJob = viewModelScope.launch {
            try {
                restoreNoSpoilers()
                restoreFavorites()
                if (!leaguesLoaded) {
                    val leagues = coroutineScope {
                        val request = async { leaguesRepository.getLeagues() }
                        try {
                            showStored()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // The stored copy is a nicety: without it the first load is simply as before.
                        }
                        request.await()
                    }
                    // One update, so the chips never show the default selection next to the real leagues.
                    val selected = currentSelection(leagues)
                    selectionRestored = true
                    leaguesLoaded = true
                    _uiState.update { it.copy(leagues = leagues, selectedLeagueIds = selected).withSections() }
                }
                val selected = _uiState.value.selectedLeagueIds
                loadUpcoming()
                if (selected.isEmpty()) {
                    publish()
                    return@launch
                }
                val page = repository.getSchedule(selected.sorted(), pageToken = null)
                events = mergeEvents(emptyList(), page.events)
                olderToken = page.olderToken
                newerToken = page.newerToken
                publish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                events = emptyList()
                _uiState.update { it.copy(status = LoadStatus.Error(e.toUserMessage())).withSections() }
            }
        }
    }

    /**
     * Shows the stored copy of the schedule of the current selection, if any, while the first load goes on.
     * It can be days old, so only what is still true shows: finished matches, and unstarted ones whose time has not
     * come. Its page tokens are not used, so it offers no paging.
     */
    private suspend fun showStored() {
        val leagues = leaguesRepository.getStoredLeagues() ?: return
        val selected = currentSelection(leagues)
        if (selected.isEmpty()) return
        val page = repository.getStoredSchedule(selected.sorted()) ?: return
        val now = clock.instant()
        val stillTrue = page.events.filter {
            it.state == MatchState.COMPLETED || (it.state == MatchState.UNSTARTED && it.startTime.isAfter(now))
        }
        if (stillTrue.isEmpty()) return
        events = mergeEvents(emptyList(), stillTrue)
        _uiState.update { it.copy(leagues = leagues, selectedLeagueIds = selected) }
        publish()
    }

    /** What the user toggled if they did, else the stored selection, else the default one. */
    private suspend fun currentSelection(leagues: List<League>): Set<String> =
        if (selectionRestored) _uiState.value.selectedLeagueIds else readStoredSelection(leagues) ?: defaultLeagueIds

    /**
     * The stored selection restricted to ids that are still in [leagues], or null to use the default
     * one: nothing stored, unreadable, or none of the stored ids exist any more. A stored empty set
     * (everything deselected) is kept as is. Runs before the first request, in the same job.
     */
    private suspend fun readStoredSelection(leagues: List<League>): Set<String>? {
        val stored = try {
            preferences.getScheduleLeagueIds()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (stored == null) return null
        val known = leagues.mapTo(HashSet()) { it.id }
        val usable = stored.filterTo(HashSet()) { it in known }
        return if (usable.isEmpty() && stored.isNotEmpty()) null else usable
    }

    private fun loadPage(older: Boolean) {
        val token = (if (older) olderToken else newerToken) ?: return
        if (pagingJob?.isActive == true || loadJob?.isActive == true || refreshJob?.isActive == true) return
        val selected = _uiState.value.selectedLeagueIds.sorted()
        _uiState.update {
            if (older) it.copy(isLoadingOlder = true, olderError = null)
            else it.copy(isLoadingNewer = true, newerError = null)
        }
        pagingJob = viewModelScope.launch {
            try {
                val page = repository.getSchedule(selected, token)
                events = mergeEvents(events, page.events)
                if (older) olderToken = page.olderToken else newerToken = page.newerToken
                publish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.toUserMessage()
                _uiState.update {
                    val idle = it.copy(isLoadingOlder = false, isLoadingNewer = false)
                    if (older) idle.copy(olderError = message) else idle.copy(newerError = message)
                }
            }
        }
    }

    /** An empty range that still has a cursor stays Content, so the user can page past it. */
    private fun publish() {
        val canPage = olderToken != null || newerToken != null
        _uiState.update {
            it.copy(
                status = if (events.isEmpty() && !canPage) LoadStatus.Empty else LoadStatus.Content,
                canLoadOlder = olderToken != null,
                canLoadNewer = newerToken != null,
                isLoadingOlder = false,
                isLoadingNewer = false,
            ).withSections()
        }
    }

    /**
     * Reloads the "Upcoming tournaments" section for the current selection plus the international leagues,
     * replacing a request still running. Independent of the schedule: nothing but the section changes, and a
     * failure leaves it empty.
     */
    private fun loadUpcoming() {
        upcomingJob?.cancel()
        val state = _uiState.value
        val leagueIds = (state.selectedLeagueIds.sorted() + InternationalLeagues.ids).distinct()
        val today = LocalDate.now(clock.withZone(zoneId))
        upcomingJob = viewModelScope.launch {
            try {
                val upcoming = standingsRepository.loadUpcomingTournaments(leagueIds, state.leagues, today)
                _uiState.update { it.copy(upcomingTournaments = upcoming) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The section is secondary: it stays as it was.
            }
        }
    }

    private fun loadLive() {
        viewModelScope.launch { refreshLive() }
    }

    /** Skipped while a live request is in flight, so requests never overlap. */
    private suspend fun refreshLive() {
        if (liveLoading) return
        liveLoading = true
        try {
            lastLiveMatches = liveRepository.getLiveMatches()
            lastLiveIds = lastLiveMatches.mapNotNullTo(HashSet()) { it.matchId }
            _uiState.update { it.withSections() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The section is secondary: keep whatever it showed (nothing, the first time).
        } finally {
            liveLoading = false
        }
    }

    /** Recomputes the sections from the loaded events, the last live feed, the selection and the toggle. */
    private fun ScheduleUiState.withSections(): ScheduleUiState {
        val shown: (ScheduleEvent) -> Boolean = { !favoritesOnly || it.involvesFavorite(favoriteNames) }
        val sections = buildScheduleSections(
            events = events.filter(shown),
            liveFeed = lastLiveIds?.let { lastLiveMatches.filter(shown) },
            liveLeagueIds = if (liveOnly) null else selectedLeagueIds,
            zoneId = zoneId,
        )
        return copy(
            liveEvents = sections.live,
            upcomingDays = sections.upcoming,
            resultDays = sections.results,
            liveMatchIds = lastLiveIds,
        )
    }

    companion object {
        const val DEFAULT_LEAGUE_ID = "98767975604431411" // Worlds
    }
}

private const val NO_FAVORITES_MESSAGE = "No favorite teams yet. Star a team in its profile."
