package com.example.lolsito.core.network

import com.example.lolsito.core.network.dto.EventDetailsResponse
import com.example.lolsito.core.network.dto.LeaguesResponse
import com.example.lolsito.core.network.dto.ScheduleResponse
import com.example.lolsito.core.network.dto.StandingsResponse
import com.example.lolsito.core.network.dto.TeamsResponse
import com.example.lolsito.core.network.dto.TournamentsResponse
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Query
import java.io.IOException

interface LolEsportsApi {
    /** [cacheControl] is only for [ONLY_STORED]; see [storedOrNull]. */
    @GET("getLeagues")
    suspend fun getLeagues(@Header("Cache-Control") cacheControl: String? = null): LeaguesResponse

    /**
     * [leagueIds] is a comma-separated list. Cursor tokens are only valid for the same filter. [cacheControl] is
     * only for [ONLY_STORED]; see [storedOrNull].
     */
    @GET("getSchedule")
    suspend fun getSchedule(
        @Query("leagueId") leagueIds: String,
        @Query("pageToken") pageToken: String? = null,
        @Header("Cache-Control") cacheControl: String? = null,
    ): ScheduleResponse

    /**
     * Events being played right now, of every league, with the same shape as a schedule page (no
     * pagination). Empty when nothing is live. Entries of another `type` than `match` (shows) are
     * possible, so callers must filter them. Never stored for offline use: stale live data would mislead.
     */
    @Headers("Cache-Control: no-store")
    @GET("getLive")
    suspend fun getLive(): ScheduleResponse

    /** [id] is the match id (the event id of a match event). */
    @GET("getEventDetails")
    suspend fun getEventDetails(@Query("id") id: String): EventDetailsResponse

    /** Tournaments of one league, newest first. */
    @GET("getTournamentsForLeague")
    suspend fun getTournamentsForLeague(@Query("leagueId") leagueId: String): TournamentsResponse

    /**
     * Standings of a tournament: rankings for group sections, and for bracket sections (Swiss included) the
     * official layout in columns and cells, with where every match slot's team comes from.
     */
    @GET("getStandingsV3")
    suspend fun getStandingsV3(@Query("tournamentId") tournamentId: String): StandingsResponse

    /**
     * One team with its players. [id] is the team id or slug; never call it without one, since the
     * unfiltered answer is every team ever listed (about 1.5 MB).
     */
    @GET("getTeams")
    suspend fun getTeams(@Query("id") id: String): TeamsResponse

    /**
     * Every team ever listed, each with its players (about 1,600 teams, 300 KB gzipped). Only the team
     * search asks for it, once, and keeps the answer; everything else uses [getTeams] with an id.
     */
    @GET("getTeams")
    suspend fun getAllTeams(): TeamsResponse
}

/** The answer of an [ONLY_STORED] [request], or null when there is no usable stored copy. */
suspend fun <T> storedOrNull(request: suspend () -> T): T? = try {
    request()
} catch (_: HttpException) {
    null
} catch (_: IOException) {
    null
} catch (_: SerializationException) {
    null
}
