package tech.softera.drivecore.domain.model

enum class SignalQuality { Good, Stale, Invalid, Unsupported }

enum class Gear { Park, Reverse, Neutral, Drive }

enum class FuelProfile { Bev, Ice }

enum class SignalSource { Simulated, Vhal, Fused }

enum class SourceMode { Standalone, VhalDriven, VhalOnly }

enum class SpeedUnit { KilometersPerHour, MilesPerHour }

enum class DriverSide { Left, Right }

enum class SignalSlot {
    Speed, Gear, Soc, Range, Power, Rpm, LongAccel, LatAccel,
    PackVoltage, PackCurrent, PackTemp, Cabin, Setpoint, Outside, Tires, Body,
}

data class VehicleSnapshot(
    val sequence: Long,
    val timestampNs: Long,
    val speedMps: Float,
    val speedLimitMps: Float,
    val gear: Gear,
    val socPercent: Float,
    val rangeM: Float,
    val powerKw: Float,
    val motorRpm: Float,
    val longAccelMps2: Float,
    val latAccelMps2: Float,
    val packVoltageV: Float,
    val packCurrentA: Float,
    val packTempC: Float,
    val cabinTempC: Float,
    val setpointC: Float,
    val outsideTempC: Float,
    val fanLevel: Int,
    val acOn: Boolean,
    val driverBeltOn: Boolean,
    val parkBrakeOn: Boolean,
    val doorOpen: List<Boolean>,
    val tirePressureKpa: List<Float>,
    val tireTempC: List<Float>,
    val quality: List<SignalQuality>,
    val fuelProfile: FuelProfile,
    val nightMode: Boolean,
    val sources: List<SignalSource>,
) {
    fun qualityOf(slot: SignalSlot): SignalQuality = quality.getOrElse(slot.ordinal) { SignalQuality.Invalid }
    fun sourceOf(slot: SignalSlot): SignalSource = sources.getOrElse(slot.ordinal) { SignalSource.Simulated }

    companion object {
        fun empty(): VehicleSnapshot = VehicleSnapshot(
            sequence = 0,
            timestampNs = 0,
            speedMps = 0f,
            speedLimitMps = 50f / 3.6f,
            gear = Gear.Park,
            socPercent = 0f,
            rangeM = 0f,
            powerKw = 0f,
            motorRpm = 0f,
            longAccelMps2 = 0f,
            latAccelMps2 = 0f,
            packVoltageV = 0f,
            packCurrentA = 0f,
            packTempC = 0f,
            cabinTempC = 0f,
            setpointC = 21f,
            outsideTempC = 20f,
            fanLevel = 0,
            acOn = false,
            driverBeltOn = true,
            parkBrakeOn = true,
            doorOpen = List(4) { false },
            tirePressureKpa = List(4) { 0f },
            tireTempC = List(4) { 0f },
            quality = List(SignalSlot.entries.size) { SignalQuality.Invalid },
            fuelProfile = FuelProfile.Bev,
            nightMode = true,
            sources = List(SignalSlot.entries.size) { SignalSource.Simulated },
        )
    }
}

fun Float.mpsToKmh(): Float = this * 3.6f
fun Float.mpsToMph(): Float = this * 2.2369363f
fun Float.kmhToMps(): Float = this / 3.6f
fun Float.metersToKm(): Float = this / 1000f
fun Float.metersToMiles(): Float = this / 1609.344f
