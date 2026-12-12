package tech.softera.drivecore.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.domain.model.AlertEvent
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.AlertRecord
import tech.softera.drivecore.domain.model.BusStats
import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.model.DecodedSignal
import tech.softera.drivecore.domain.model.DrivingRestrictions
import tech.softera.drivecore.domain.model.EngineHealth
import tech.softera.drivecore.domain.model.FaultKind
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.PropertyObservation
import tech.softera.drivecore.domain.model.ScenarioSample
import tech.softera.drivecore.domain.model.SessionSummary
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.model.UserSettings
import tech.softera.drivecore.domain.model.VehiclePropertyInfo
import tech.softera.drivecore.domain.model.VehicleSnapshot

interface TelemetryRepository {
    val snapshot: StateFlow<VehicleSnapshot>
    val alerts: SharedFlow<AlertEvent>
    val health: StateFlow<EngineHealth>
    fun frames(): Flow<List<CanFrame>>
    suspend fun start()
    suspend fun stop()
    suspend fun setMonitorAttached(attached: Boolean)
    suspend fun setSourceMode(mode: SourceMode)
    suspend fun setExternalInputs(speedMps: Float?, gear: Gear?)
    suspend fun loadScenario(rows: List<ScenarioSample>): AppResult<Unit>
    suspend fun setPolicy(policy: AlertPolicy): AppResult<Unit>
    suspend fun injectFault(kind: FaultKind, param: Float)
    suspend fun clearFaults()
    suspend fun setClimate(setpointC: Float, fan: Int, acOn: Boolean)
}

interface LiveVehicleSignals {
    val reading: StateFlow<tech.softera.drivecore.domain.model.VhalReading>
}

interface VehiclePropertyRepository {
    fun listProperties(): Flow<List<VehiclePropertyInfo>>
    fun observe(propertyId: Int, areaId: Int, rateHz: Float): Flow<PropertyObservation>
    suspend fun readDriverSeat(): Int?
    suspend fun readFuelProfile(): tech.softera.drivecore.domain.model.FuelProfile?
}

interface DrivingRestrictionsRepository {
    val restrictions: StateFlow<DrivingRestrictions>
}

interface SessionRepository {
    fun observeSessions(): Flow<List<SessionSummary>>
    suspend fun get(id: String): SessionSummary?
    suspend fun start(scenarioId: String, mode: SourceMode): SessionSummary
    suspend fun finish(id: String, stats: SessionSummary): AppResult<SessionSummary>
    suspend fun delete(id: String)
    suspend fun deleteOlderThan(days: Int): Int
}

interface AlertRepository {
    fun observeHistory(): Flow<List<AlertRecord>>
    suspend fun record(event: AlertEvent, sessionId: String?)
    suspend fun active(): List<tech.softera.drivecore.domain.model.ActiveAlert>
    suspend fun clear(alertKey: String, atMs: Long)
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

interface ScenarioCatalog {
    suspend fun load(id: String): List<ScenarioSample>
    fun ids(): List<String>
}

fun decodeCanFrame(frame: CanFrame): List<DecodedSignal> = tech.softera.drivecore.domain.can.DbcCatalog.decode(frame)
