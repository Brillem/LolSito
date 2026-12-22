package com.example.lolsito.testutil

import com.example.lolsito.feature.teams.domain.TeamProfile
import com.example.lolsito.feature.teams.domain.TeamsRepository
import kotlinx.coroutines.CompletableDeferred

/** Knows the teams in [profiles] by id; any other id is an unknown team. */
class FakeTeamsRepository : TeamsRepository {
    val profiles = mutableMapOf<String, TeamProfile>()
    val requests = mutableListOf<String>()
    var error: Throwable? = null

    /** When set, getTeam suspends on it after counting the request. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getTeam(id: String): TeamProfile? {
        requests += id
        gate?.await()
        error?.let { throw it }
        return profiles[id]
    }
}
