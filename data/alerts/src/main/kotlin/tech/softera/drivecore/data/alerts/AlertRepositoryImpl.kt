package tech.softera.drivecore.data.alerts

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import tech.softera.drivecore.database.AlertEntity
import tech.softera.drivecore.database.DriveCoreDatabase
import tech.softera.drivecore.domain.model.ActiveAlert
import tech.softera.drivecore.domain.model.AlertEvent
import tech.softera.drivecore.domain.model.AlertPhase
import tech.softera.drivecore.domain.model.AlertRecord
import tech.softera.drivecore.domain.model.AlertType
import tech.softera.drivecore.domain.model.Severity
import tech.softera.drivecore.domain.repository.AlertRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertRepositoryImpl @Inject constructor(db: DriveCoreDatabase) : AlertRepository {
    private val dao = db.alerts()
    private val active = MutableStateFlow<List<ActiveAlert>>(emptyList())

    override fun observeHistory(): Flow<List<AlertRecord>> = dao.observe().map { rows ->
        rows.map {
            AlertRecord(it.id, it.alertKey, AlertType.valueOf(it.type), Severity.valueOf(it.severity), it.raisedAt, it.clearedAt, it.value, it.sessionId)
        }
    }

    override suspend fun record(event: AlertEvent, sessionId: String?) {
        val key = "${event.type.name}:${event.aux}"
        if (event.phase == AlertPhase.Raised) {
            active.update { it.filterNot { item -> item.id == key } + ActiveAlert(key, event.type, event.severity, event.timestampNs / 1_000_000, event.value, event.threshold, event.aux) }
            dao.insert(AlertEntity(alertKey = key, type = event.type.name, severity = event.severity.name, raisedAt = event.timestampNs / 1_000_000, clearedAt = null, value = event.value, sessionId = sessionId))
        } else {
            active.update { it.filterNot { item -> item.id == key } }
            dao.clear(key, event.timestampNs / 1_000_000)
        }
    }

    override suspend fun active(): List<ActiveAlert> = active.value

    override suspend fun clear(alertKey: String, atMs: Long) {
        active.update { rows -> rows.map { if (it.id == alertKey) it.copy(snoozedUntilMs = atMs + 300_000) else it } }
        dao.clear(alertKey, atMs)
    }
}
