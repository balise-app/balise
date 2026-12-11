package app.balise.ui.day

import app.balise.core.model.DayDetail
import app.balise.core.model.DaySummary
import app.balise.core.model.Jump
import app.balise.core.model.Sample
import app.balise.core.model.Segment
import app.balise.core.model.Sport
import app.balise.core.repo.DayRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory days for screen tests. Only the read side and setPowder do anything. */
class FakeDayRepository(details: List<DayDetail>) : DayRepository {
    val store = MutableStateFlow(details)
    override fun observeDays(): Flow<List<DaySummary>> = store.map { l -> l.map { it.summary } }
    override fun observeDay(dayId: Long): Flow<DayDetail?> = store.map { l -> l.firstOrNull { it.summary.dayId == dayId } }
    override suspend fun setPowder(dayId: Long, powder: Boolean) {
        store.value = store.value.map { if (it.summary.dayId == dayId) it.copy(summary = it.summary.copy(powder = powder)) else it }
    }
    override suspend fun startDay(sport: Sport, startMs: Long) = 0L
    override suspend fun endDay(dayId: Long, endMs: Long) {}
    override suspend fun addSamples(dayId: Long, samples: List<Sample>) {}
    override suspend fun addSegment(dayId: Long, segment: Segment) {}
    override suspend fun addJump(dayId: Long, jump: Jump) {}
    override suspend fun setResort(dayId: Long, resortName: String) {}
    override suspend fun gpx(dayId: Long) = ""
}
