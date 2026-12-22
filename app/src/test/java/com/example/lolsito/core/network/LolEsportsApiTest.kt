package com.example.lolsito.core.network

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import com.example.lolsito.testutil.Fixtures
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LolEsportsApiTest {

    private val server = MockWebServer()
    private lateinit var api: LolEsportsApi

    @Before
    fun setUp() {
        server.start()
        api = NetworkModule.createApi(
            baseUrl = server.url("/persisted/gw/").toString(),
            client = NetworkModule.createOkHttpClient(OkHttpClient.Builder()),
        )
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `getSchedule sends api key, locale and filters`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getSchedule_worlds.json")).build())

        val response = api.getSchedule(leagueIds = "1,2", pageToken = "tok")

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getSchedule", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals("1,2", request.url.queryParameter("leagueId"))
        assertEquals("tok", request.url.queryParameter("pageToken"))
        assertEquals(80, response.data.schedule.events.size)
    }

    @Test
    fun `a dozen requests are on their way at once, so none waits behind the others`() = runTest {
        val body = Fixtures.read("getLeagues.json")
        val arrived = CountDownLatch(12)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                arrived.countDown()
                // Nobody is answered until all have arrived; a queued request never would.
                val allHere = arrived.await(3, TimeUnit.SECONDS)
                return if (allHere) MockResponse.Builder().body(body).build() else MockResponse.Builder().code(503).build()
            }
        }

        val answers = List(12) { async { runCatching { api.getLeagues() } } }.awaitAll()

        assertTrue(answers.all { it.isSuccess })
    }

    @Test
    fun `getLeagues sends api key and parses`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getLeagues.json")).build())

        val response = api.getLeagues()

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getLeagues", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals(51, response.data.leagues.size)
    }

    @Test
    fun `getEventDetails sends api key, locale and id`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getEventDetails.json")).build())

        val response = api.getEventDetails(id = "115660588583040710")

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getEventDetails", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals("115660588583040710", request.url.queryParameter("id"))
        assertEquals(5, response.data.event?.match?.games?.size)
    }

    @Test
    fun `getTournamentsForLeague sends api key, locale and league id`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getTournamentsForLeague_worlds.json")).build())

        val response = api.getTournamentsForLeague(leagueId = "98767975604431411")

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getTournamentsForLeague", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals("98767975604431411", request.url.queryParameter("leagueId"))
        assertEquals(11, response.data.leagues.single().tournaments.size)
    }

    @Test
    fun `getStandingsV3 sends api key, locale and tournament id`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getStandingsV3_worlds2026.json")).build())

        val response = api.getStandingsV3(tournamentId = "115660540725177488")

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getStandingsV3", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals("115660540725177488", request.url.queryParameter("tournamentId"))
        val stages = response.data.standings.single().stages
        assertEquals(3, stages.size)
        val knockouts = stages.last().sections.single()
        assertEquals("bracket", knockouts.type)
        assertEquals(listOf("Quarterfinals", "Semifinals", "Finals"), knockouts.columns.map { it.cells.single().name })
        val origin = knockouts.columns[1].cells.single().matches.first().teams.first().origin
        assertEquals("match", origin?.type)
        assertEquals("match_d6ae207aa0", origin?.structuralId)
        assertEquals(1, origin?.slot)
    }

    @Test
    fun `getLive sends api key and locale and parses the live fixture`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getLive_live.json")).build())

        val response = api.getLive()

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getLive", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        val event = response.data.schedule.events.single()
        assertEquals("match", event.type)
        assertEquals("inProgress", event.state)
        assertEquals("117393366911740182", event.league?.id)
        assertEquals("117393592614464348", event.match?.id)
    }

    @Test
    fun `getTeams sends api key, locale and the team id and parses one team with its players`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getTeams_t1.json")).build())

        val response = api.getTeams(id = "98767991853197861")

        val request = server.takeRequest()
        assertEquals(ApiConfig.API_KEY, request.headers["x-api-key"])
        assertEquals("/persisted/gw/getTeams", request.url.encodedPath)
        assertEquals("en-US", request.url.queryParameter("hl"))
        assertEquals("98767991853197861", request.url.queryParameter("id"))
        val team = response.data.teams.single()
        assertEquals("t1", team.slug)
        assertEquals("LCK", team.homeLeague?.name)
        assertEquals(14, team.players.size)
        assertEquals("Faker", team.players.single { it.id == "98767991747728851" }.summonerName)
    }

    @Test
    fun `getLive parses the empty fixture as no events`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("getLive.json")).build())

        assertEquals(emptyList<Any>(), api.getLive().data.schedule.events)
    }
}
