package tech.softera.drivecore.telemetry

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.BufferOverflow
import tech.softera.drivecore.common.DrainDispatcher
import tech.softera.drivecore.domain.model.AlertEvent
import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.model.EngineHealth
import tech.softera.drivecore.domain.model.VehicleSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.measureNanoTime

@Singleton
class NativeTelemetrySource @Inject internal constructor(
    private val engine: NativeEngine,
    @DrainDispatcher private val drain: CoroutineDispatcher,
) : AutoCloseable {
    private val snapshotBuf = ByteBuffer.allocateDirect(WireFormat.SNAPSHOT_BYTES).order(ByteOrder.nativeOrder())
    private val frameBuf = ByteBuffer.allocateDirect(WireFormat.CAN_BYTES * 64).order(ByteOrder.nativeOrder())
    private val alertBuf = ByteBuffer.allocateDirect(WireFormat.ALERT_BYTES * 32).order(ByteOrder.nativeOrder())
    private val logBuf = ByteBuffer.allocateDirect(96 * 16).order(ByteOrder.nativeOrder())
    private val stats = LongArray(16)
    private val _snapshot = MutableStateFlow(VehicleSnapshot.empty())
    private val _alerts = MutableSharedFlow<AlertEvent>(replay = 0, extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.SUSPEND)
    private val _frames = MutableSharedFlow<List<CanFrame>>(replay = 0, extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val _health = MutableStateFlow(EngineHealth(0, 0, 0, 0, 0f, 0f, 0, 0, 0f, 0, 0))
    val snapshot: StateFlow<VehicleSnapshot> = _snapshot.asStateFlow()
    val alerts: SharedFlow<AlertEvent> = _alerts.asSharedFlow()
    val frames: SharedFlow<List<CanFrame>> = _frames.asSharedFlow()
    val health: StateFlow<EngineHealth> = _health.asStateFlow()
    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        engine.start()
        job = scope.launch(drain) {
            while (isActive) {
                val nanos = measureNanoTime {
                    engine.readSnapshot(snapshotBuf)
                    _snapshot.value = WireFormat.decodeSnapshot(snapshotBuf)
                    val alertsN = engine.drainAlerts(alertBuf, 32)
                    WireFormat.decodeAlerts(alertBuf, alertsN).forEach { _alerts.emit(it) }
                    val framesN = engine.drainFrames(frameBuf, 64)
                    if (framesN > 0) _frames.emit(WireFormat.decodeFrames(frameBuf, framesN))
                    val logs = engine.drainLogs(logBuf, 16)
                    if (logs > 0) android.util.Log.d("dc-drain", "native logs=$logs")
                    engine.readStats(stats)
                }
                _health.value = EngineHealth(
                    tickP50Us = stats[0],
                    tickP99Us = stats[1],
                    tickMaxUs = stats[2],
                    droppedFrames = stats[3],
                    frameRingFillPercent = stats[4] / 10f,
                    alertRingFillPercent = stats[5] / 10f,
                    drainLatencyP99Us = nanos / 1_000,
                    nativeHeapBytes = stats[8],
                    busLoadPercent = stats[10] / 10f,
                    framesPerSec = stats[11].toInt(),
                    tickCount = stats[9],
                )
                kotlinx.coroutines.delay(16)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        engine.stop()
    }

    fun loadScenario(buffer: ByteBuffer, rows: Int) = engine.loadScenario(buffer, rows)
    fun setPolicy(buffer: ByteBuffer) = engine.setAlertPolicy(buffer)
    fun setMode(mode: Int) = engine.setRunMode(mode)
    fun setExternal(speed: Float, gear: Int) = engine.setExternalInputs(speed, gear)
    fun clearExternal() = engine.clearExternalInputs()
    fun inject(type: Int, param: Float) = engine.injectFault(type, param)
    fun monitor(attached: Boolean) = engine.setMonitorAttached(attached)
    fun climate(setpoint: Float, fan: Int, ac: Boolean) = engine.setClimate(setpoint, fan, if (ac) 1 else 0)

    override fun close() {
        stop()
        engine.close()
        (drain as? AutoCloseable)?.close()
    }
}
