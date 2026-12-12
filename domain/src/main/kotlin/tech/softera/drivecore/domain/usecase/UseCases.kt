package tech.softera.drivecore.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.domain.model.ActiveAlert
import tech.softera.drivecore.domain.model.AlertEvent
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.AlertRecord
import tech.softera.drivecore.domain.model.BusStats
import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.model.DecodedSignal
import tech.softera.drivecore.domain.model.DrivingRestrictions
import tech.softera.drivecore.domain.model.EngineHealth
import tech.softera.drivecore.domain.model.FaultKind
import tech.softera.drivecore.domain.model.PropertyObservation
import tech.softera.drivecore.domain.model.ScenarioSample
import tech.softera.drivecore.domain.model.SessionSummary
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.model.SpeedUnit
import tech.softera.drivecore.domain.model.UserSettings
import tech.softera.drivecore.domain.model.VehiclePropertyInfo
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.policy.selectBanner
import tech.softera.drivecore.domain.policy.validate
import tech.softera.drivecore.domain.repository.AlertRepository
import tech.softera.drivecore.domain.repository.DrivingRestrictionsRepository
import tech.softera.drivecore.domain.repository.ScenarioCatalog
import tech.softera.drivecore.domain.repository.SessionRepository
import tech.softera.drivecore.domain.repository.SettingsRepository
import tech.softera.drivecore.domain.repository.TelemetryRepository
import tech.softera.drivecore.domain.repository.VehiclePropertyRepository
import tech.softera.drivecore.domain.repository.decodeCanFrame
import javax.inject.Inject

class ObserveVehicleSnapshotUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): StateFlow<VehicleSnapshot> = telemetry.snapshot
}

class ObserveActiveAlertsUseCase @Inject constructor(private val alerts: AlertRepository) {
    suspend operator fun invoke(): List<ActiveAlert> = alerts.active()
}

class ObserveBannerUseCase @Inject constructor(private val alerts: AlertRepository) {
    suspend operator fun invoke(nowMs: Long): ActiveAlert? = selectBanner(alerts.active(), nowMs)
}

class ObserveDisplayUnitsUseCase @Inject constructor(private val settings: SettingsRepository) {
    operator fun invoke(): Flow<SpeedUnit> = settings.settings.map { it.speedUnit }
}

class ObserveRestrictionsUseCase @Inject constructor(private val restrictions: DrivingRestrictionsRepository) {
    operator fun invoke(): StateFlow<DrivingRestrictions> = restrictions.restrictions
}

class ObserveTireStatusUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): StateFlow<VehicleSnapshot> = telemetry.snapshot
}

class ObserveClimateUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): StateFlow<VehicleSnapshot> = telemetry.snapshot
}

class SetSimulatedClimateSetpointUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    suspend operator fun invoke(setpointC: Float, fan: Int, acOn: Boolean) = telemetry.setClimate(setpointC, fan, acOn)
}

class AcknowledgeWarningUseCase @Inject constructor(private val alerts: AlertRepository) {
    suspend operator fun invoke(alertKey: String, atMs: Long) = alerts.clear(alertKey, atMs)
}

class GetAlertHistoryUseCase @Inject constructor(private val alerts: AlertRepository) {
    operator fun invoke(): Flow<List<AlertRecord>> = alerts.observeHistory()
}

class UpdateAlertPolicyUseCase @Inject constructor(
    private val telemetry: TelemetryRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(policy: AlertPolicy): AppResult<Unit> {
        val valid = policy.validate()
        if (valid is AppResult.Failure) return valid
        settings.update { it.copy(policy = policy) }
        return telemetry.setPolicy(policy)
    }
}

class ObserveCanFramesUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): Flow<List<CanFrame>> = telemetry.frames()
    suspend fun attach() = telemetry.setMonitorAttached(true)
    suspend fun detach() = telemetry.setMonitorAttached(false)
}

class DecodeFrameUseCase @Inject constructor() {
    operator fun invoke(frame: CanFrame): List<DecodedSignal> = decodeCanFrame(frame)
}

class ObserveBusStatsUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): StateFlow<EngineHealth> = telemetry.health
    fun asBusStats(health: EngineHealth) = BusStats(health.busLoadPercent, health.framesPerSec, health.droppedFrames)
}

class ListVehiclePropertiesUseCase @Inject constructor(private val vehicles: VehiclePropertyRepository) {
    operator fun invoke(): Flow<List<VehiclePropertyInfo>> = vehicles.listProperties()
}

class ObservePropertyUseCase @Inject constructor(private val vehicles: VehiclePropertyRepository) {
    operator fun invoke(propertyId: Int, areaId: Int, rateHz: Float): Flow<PropertyObservation> =
        vehicles.observe(propertyId, areaId, rateHz)
}

class StartSimulationUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    suspend operator fun invoke() = telemetry.start()
}

class StopSimulationUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    suspend operator fun invoke() = telemetry.stop()
}

class SelectScenarioUseCase @Inject constructor(
    private val catalog: ScenarioCatalog,
    private val telemetry: TelemetryRepository,
) {
    suspend operator fun invoke(id: String): AppResult<Unit> = telemetry.loadScenario(catalog.load(id))
}

class InjectFaultUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    suspend operator fun invoke(kind: FaultKind, param: Float) = telemetry.injectFault(kind, param)
    suspend fun clear() = telemetry.clearFaults()
}

class ObserveEngineHealthUseCase @Inject constructor(private val telemetry: TelemetryRepository) {
    operator fun invoke(): StateFlow<EngineHealth> = telemetry.health
}

class SetSourceModeUseCase @Inject constructor(
    private val telemetry: TelemetryRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(mode: SourceMode) {
        settings.update { it.copy(sourceMode = mode) }
        telemetry.setSourceMode(mode)
    }
}

class StartRecordingUseCase @Inject constructor(
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(scenarioId: String): SessionSummary {
        val mode = settings.settings.first().sourceMode
        return sessions.start(scenarioId, mode)
    }
}

class StopRecordingUseCase @Inject constructor(private val sessions: SessionRepository) {
    suspend operator fun invoke(id: String, stats: SessionSummary): AppResult<SessionSummary> = sessions.finish(id, stats)
}

class ObserveSessionsUseCase @Inject constructor(private val sessions: SessionRepository) {
    operator fun invoke(): Flow<List<SessionSummary>> = sessions.observeSessions()
}

class GetSessionDetailUseCase @Inject constructor(private val sessions: SessionRepository) {
    suspend operator fun invoke(id: String): SessionSummary? = sessions.get(id)
}

class DeleteSessionUseCase @Inject constructor(private val sessions: SessionRepository) {
    suspend operator fun invoke(id: String) = sessions.delete(id)
}

class ObserveSettingsUseCase @Inject constructor(private val settings: SettingsRepository) {
    operator fun invoke(): Flow<UserSettings> = settings.settings
}

class UpdateSettingsUseCase @Inject constructor(private val settings: SettingsRepository) {
    suspend operator fun invoke(transform: (UserSettings) -> UserSettings) = settings.update(transform)
}
