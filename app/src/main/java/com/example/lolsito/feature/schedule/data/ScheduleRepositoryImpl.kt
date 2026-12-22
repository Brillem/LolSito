package com.example.lolsito.feature.schedule.data

import com.example.lolsito.core.network.LolEsportsApi
import com.example.lolsito.core.network.ONLY_STORED
import com.example.lolsito.core.network.storedOrNull
import com.example.lolsito.feature.schedule.domain.SchedulePage
import com.example.lolsito.feature.schedule.domain.ScheduleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The DTO to domain mapping runs on [mapperDispatcher], off the main thread. */
class ScheduleRepositoryImpl(
    private val api: LolEsportsApi,
    private val mapperDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ScheduleRepository {
    override suspend fun getSchedule(leagueIds: List<String>, pageToken: String?): SchedulePage {
        val response = api.getSchedule(leagueIds.joinToString(","), pageToken)
        return withContext(mapperDispatcher) { response.data.schedule.toSchedulePage() }
    }

    override suspend fun getStoredSchedule(leagueIds: List<String>): SchedulePage? {
        val response = storedOrNull { api.getSchedule(leagueIds.joinToString(","), cacheControl = ONLY_STORED) } ?: return null
        return withContext(mapperDispatcher) { response.data.schedule.toSchedulePage() }
    }
}
