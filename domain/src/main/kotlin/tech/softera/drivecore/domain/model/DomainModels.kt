package tech.softera.drivecore.domain.model

enum class AlertType {
    Overspeed, TireLow, TireCritical, SocLow, SocCritical, BatteryWarn, BatteryCritical,
    HarshBrake, DoorOpenMoving, Seatbelt, SignalLost, E2eFailure,
}

enum class Severity { Info, Warning, Critical }

enum class AlertPhase { Raised, Cleared }

data class AlertEvent(
    val timestampNs: Long,
    val type: AlertType,
    val severity: Severity,
    val phase: AlertPhase,
    val aux: Int,
    val value: Float,
    val threshold: Float,
)

data class ActiveAlert(
    val id: String,
    val type: AlertType,
    val severity: Severity,
    val raisedAtMs: Long,
    val value: Float,
    val threshold: Float,
    val aux: Int,
    val snoozedUntilMs: Long? = null,
)

data class AlertRecord(
    val id: Long,
    val alertKey: String,
    val type: AlertType,
    val severity: Severity,
    val raisedAtMs: Long,
    val clearedAtMs: Long?,
    val value: Float,
    val sessionId: String?,
)

data class AlertPolicy(
    val overspeedFactor: Float = 1.05f,
    val speedLimitMps: Float = 50f / 3.6f,
    val tireLowKpa: Float = 180f,
    val tireLowClearKpa: Float = 190f,
    val tireCriticalKpa: Float = 140f,
    val tireCriticalClearKpa: Float = 190f,
    val tireRapidKpaPerMin: Float = 10f,
    val socWarnPercent: Float = 15f,
    val socWarnClearPercent: Float = 17f,
    val socCritPercent: Float = 5f,
    val socCritClearPercent: Float = 7f,
    val battWarnC: Float = 55f,
    val battWarnClearC: Float = 52f,
    val battCritC: Float = 60f,
    val battCritClearC: Float = 57f,
    val harshBrakeMps2: Float = 4f,
    val doorRaiseMps: Float = 5f / 3.6f,
    val doorClearMps: Float = 3f / 3.6f,
    val beltRaiseMps: Float = 10f / 3.6f,
    val overspeedRaiseMs: Int = 2_000,
    val overspeedClearMs: Int = 3_000,
    val harshBrakeMs: Int = 150,
    val e2eFailStreak: Int = 3,
    val e2eRecoverFrames: Int = 10,
    val signalLostFactor: Int = 3,
    val signalLostClearMs: Int = 1_000,
)

data class CanFrame(
    val timestampNs: Long,
    val id: Int,
    val dlc: Int,
    val extended: Boolean,
    val error: Boolean,
    val e2eFail: Boolean,
    val data: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CanFrame) return false
        return timestampNs == other.timestampNs && id == other.id && dlc == other.dlc &&
            extended == other.extended && error == other.error && e2eFail == other.e2eFail &&
            data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = timestampNs.hashCode()
        result = 31 * result + id
        result = 31 * result + data.contentHashCode()
        return result
    }
}

data class DecodedSignal(val name: String, val physical: Double, val unit: String)

data class BusStats(val loadPercent: Float, val framesPerSec: Int, val droppedFrames: Long)

data class EngineHealth(
    val tickP50Us: Long,
    val tickP99Us: Long,
    val tickMaxUs: Long,
    val droppedFrames: Long,
    val frameRingFillPercent: Float,
    val alertRingFillPercent: Float,
    val drainLatencyP99Us: Long,
    val nativeHeapBytes: Long,
    val busLoadPercent: Float,
    val framesPerSec: Int,
    val tickCount: Long,
)

enum class FaultKind { EcuSilent, BusOff, CrcCorrupt, StuckSignal, FrameDrop }

data class SessionSummary(
    val id: String,
    val startedAtMs: Long,
    val endedAtMs: Long?,
    val scenarioId: String,
    val sourceMode: SourceMode,
    val distanceM: Double,
    val energyWh: Double,
    val maxSpeedKmh: Float,
    val maxDecelMps2: Float,
    val frameCount: Long,
    val droppedFrames: Long,
    val logPath: String?,
)

data class UserSettings(
    val speedUnit: SpeedUnit = SpeedUnit.KilometersPerHour,
    val driverSideOverride: DriverSide? = null,
    val backgroundMonitoring: Boolean = false,
    val logRetentionDays: Int = 14,
    val sourceMode: SourceMode = SourceMode.VhalDriven,
    val policy: AlertPolicy = AlertPolicy(),
    val showRestrictionOverlay: Boolean = false,
)

data class DrivingRestrictions(
    val requiresDistractionOptimization: Boolean = false,
    val noKeyboard: Boolean = false,
    val noFiltering: Boolean = false,
    val limitContent: Boolean = false,
    val maxCumulativeContentItems: Int = Int.MAX_VALUE,
    val limitStringLength: Boolean = false,
    val maxRestrictedStringLength: Int = Int.MAX_VALUE,
    val noSetup: Boolean = false,
    val noConfig: Boolean = false,
    val noVideo: Boolean = false,
    val noTextMessage: Boolean = false,
    val noDialpad: Boolean = false,
) {
    companion object {
        val Parked = DrivingRestrictions()
    }
}

data class VhalReading(
    val speedMps: Float? = null,
    val speedQuality: SignalQuality = SignalQuality.Unsupported,
    val gear: Gear? = null,
    val gearQuality: SignalQuality = SignalQuality.Unsupported,
    val socPercent: Float? = null,
    val socQuality: SignalQuality = SignalQuality.Unsupported,
    val rangeM: Float? = null,
    val rangeQuality: SignalQuality = SignalQuality.Unsupported,
    val rpm: Float? = null,
    val rpmQuality: SignalQuality = SignalQuality.Unsupported,
    val outsideC: Float? = null,
    val outsideQuality: SignalQuality = SignalQuality.Unsupported,
    val cabinC: Float? = null,
    val setpointC: Float? = null,
    val fan: Int? = null,
    val acOn: Boolean? = null,
    val tireKpa: List<Float>? = null,
    val tireQuality: SignalQuality = SignalQuality.Unsupported,
    val nightMode: Boolean? = null,
    val fuelProfile: FuelProfile? = null,
    val speedUnit: SpeedUnit? = null,
)

data class VehiclePropertyInfo(
    val id: Int,
    val name: String,
    val access: String,
    val changeMode: String,
    val areaIds: List<Int>,
    val minSampleHz: Float,
    val maxSampleHz: Float,
    val permissionHint: String?,
)

data class PropertyObservation(
    val propertyId: Int,
    val areaId: Int,
    val status: SignalQuality,
    val valueText: String,
    val timestampNs: Long,
)
