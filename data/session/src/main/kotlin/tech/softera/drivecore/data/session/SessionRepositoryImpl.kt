package tech.softera.drivecore.data.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.database.DriveCoreDatabase
import tech.softera.drivecore.database.SessionEntity
import tech.softera.drivecore.domain.model.SessionSummary
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.repository.SessionRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(db: DriveCoreDatabase) : SessionRepository {
    private val dao = db.sessions()

    override fun observeSessions(): Flow<List<SessionSummary>> = dao.observe().map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: String): SessionSummary? = dao.get(id)?.toDomain()

    override suspend fun start(scenarioId: String, mode: SourceMode): SessionSummary {
        val created = SessionSummary(UUID.randomUUID().toString(), System.currentTimeMillis(), null, scenarioId, mode, 0.0, 0.0, 0f, 0f, 0, 0, null)
        dao.upsert(created.toEntity())
        return created
    }

    override suspend fun finish(id: String, stats: SessionSummary): AppResult<SessionSummary> {
        val existing = dao.get(id) ?: return AppResult.Failure(tech.softera.drivecore.common.AppError.Storage("Missing session"))
        val done = stats.copy(id = id, startedAtMs = existing.startedAt, endedAtMs = System.currentTimeMillis())
        dao.upsert(done.toEntity())
        return AppResult.Success(done)
    }

    override suspend fun delete(id: String) = dao.delete(id)

    override suspend fun deleteOlderThan(days: Int): Int {
        val before = System.currentTimeMillis() - days * 86_400_000L
        return dao.deleteEndedBefore(before)
    }
}

private fun SessionEntity.toDomain() = SessionSummary(id, startedAt, endedAt, scenarioId, SourceMode.valueOf(sourceMode), distanceM, energyWh, maxSpeedKmh, maxDecelMps2, frameCount, droppedFrames, logPath)

private fun SessionSummary.toEntity() = SessionEntity(id, startedAtMs, endedAtMs, scenarioId, sourceMode.name, distanceM, energyWh, maxSpeedKmh, maxDecelMps2, frameCount, droppedFrames, logPath)
