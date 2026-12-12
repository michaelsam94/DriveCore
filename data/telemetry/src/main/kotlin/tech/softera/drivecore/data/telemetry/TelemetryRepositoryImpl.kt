package tech.softera.drivecore.data.telemetry

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.domain.fusion.fuseSnapshot
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.EngineHealth
import tech.softera.drivecore.domain.model.FaultKind
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.ScenarioSample
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.policy.validate
import tech.softera.drivecore.domain.repository.LiveVehicleSignals
import tech.softera.drivecore.domain.repository.TelemetryRepository
import tech.softera.drivecore.telemetry.NativeTelemetrySource
import tech.softera.drivecore.telemetry.WireFormat
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelemetryRepositoryImpl @Inject constructor(
    private val native: NativeTelemetrySource,
    live: LiveVehicleSignals,
) : TelemetryRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mode = MutableStateFlow(SourceMode.VhalDriven)
    private val policyBuf = ByteBuffer.allocateDirect(WireFormat.POLICY_BYTES)
    private val scenarioBuf = ByteBuffer.allocateDirect(WireFormat.SCENARIO_ROW_BYTES * 4096)

    override val snapshot: StateFlow<VehicleSnapshot> = combine(native.snapshot, live.reading, mode) { sim, reading, source ->
        fuseSnapshot(sim, reading, source)
    }.stateIn(scope, SharingStarted.Eagerly, VehicleSnapshot.empty())

    init {
        scope.launch {
            combine(live.reading, mode) { reading, source -> reading to source }.collect { (reading, source) ->
                val speed = reading.speedMps
                val gear = reading.gear
                if (source == SourceMode.VhalDriven && speed != null && gear != null &&
                    reading.speedQuality == SignalQuality.Good && reading.gearQuality == SignalQuality.Good
                ) {
                    native.setExternal(speed, gear.ordinal)
                }
            }
        }
    }

    override val alerts = native.alerts
    override val health: StateFlow<EngineHealth> = native.health
    override fun frames() = native.frames

    override suspend fun start() = native.start(scope)
    override suspend fun stop() = native.stop()
    override suspend fun setMonitorAttached(attached: Boolean) = native.monitor(attached)
    override suspend fun setSourceMode(mode: SourceMode) {
        this.mode.value = mode
        native.setMode(mode.ordinal)
        if (mode != SourceMode.VhalDriven) native.clearExternal()
    }

    override suspend fun setExternalInputs(speedMps: Float?, gear: Gear?) {
        if (speedMps == null || gear == null) native.clearExternal() else native.setExternal(speedMps, gear.ordinal)
    }

    override suspend fun loadScenario(rows: List<ScenarioSample>): AppResult<Unit> {
        if (rows.size * WireFormat.SCENARIO_ROW_BYTES > scenarioBuf.capacity()) {
            return AppResult.Failure(tech.softera.drivecore.common.AppError.NativeEngineFailure(-7))
        }
        WireFormat.encodeScenario(rows, scenarioBuf)
        val code = native.loadScenario(scenarioBuf, rows.size)
        return if (code == 0) AppResult.Success(Unit) else AppResult.Failure(tech.softera.drivecore.common.AppError.NativeEngineFailure(code))
    }

    override suspend fun setPolicy(policy: AlertPolicy): AppResult<Unit> {
        val valid = policy.validate()
        if (valid is AppResult.Failure) return valid
        WireFormat.encodePolicy(policy, policyBuf)
        val code = native.setPolicy(policyBuf)
        return if (code == 0) AppResult.Success(Unit) else AppResult.Failure(tech.softera.drivecore.common.AppError.NativeEngineFailure(code))
    }

    override suspend fun injectFault(kind: FaultKind, param: Float) {
        val type = when (kind) {
            FaultKind.EcuSilent -> 1
            FaultKind.BusOff -> 2
            FaultKind.CrcCorrupt -> 3
            FaultKind.StuckSignal -> 4
            FaultKind.FrameDrop -> 5
        }
        native.inject(type, param)
    }

    override suspend fun clearFaults() = native.inject(0, 0f)
    override suspend fun setClimate(setpointC: Float, fan: Int, acOn: Boolean) = native.climate(setpointC, fan, acOn)
}
