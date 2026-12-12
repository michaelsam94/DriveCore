package tech.softera.drivecore.domain.fusion

import tech.softera.drivecore.domain.model.FuelProfile
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SignalSlot
import tech.softera.drivecore.domain.model.SignalSource
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.model.VhalReading

fun fuseSnapshot(native: VehicleSnapshot, vhal: VhalReading, mode: SourceMode): VehicleSnapshot {
    return when (mode) {
        SourceMode.Standalone -> native.withSources(SignalSource.Simulated)
        SourceMode.VhalOnly -> vhalOnly(native, vhal)
        SourceMode.VhalDriven -> vhalDriven(native, vhal)
    }
}

private fun vhalDriven(native: VehicleSnapshot, vhal: VhalReading): VehicleSnapshot {
    val sources = native.sources.toMutableList()
    val quality = native.quality.toMutableList()
    val speed = if (vhal.speedMps != null && vhal.speedQuality == SignalQuality.Good) {
        sources[SignalSlot.Speed.ordinal] = SignalSource.Vhal
        quality[SignalSlot.Speed.ordinal] = SignalQuality.Good
        vhal.speedMps
    } else {
        native.speedMps
    }
    val gear = if (vhal.gear != null && vhal.gearQuality == SignalQuality.Good) {
        sources[SignalSlot.Gear.ordinal] = SignalSource.Vhal
        quality[SignalSlot.Gear.ordinal] = SignalQuality.Good
        vhal.gear
    } else {
        native.gear
    }
    val soc = overlay(vhal.socPercent, vhal.socQuality, native.socPercent, SignalSlot.Soc, sources, quality) { native.socPercent }
    val range = overlay(vhal.rangeM, vhal.rangeQuality, native.rangeM, SignalSlot.Range, sources, quality) { native.rangeM }
    return native.copy(
        speedMps = speed,
        gear = gear,
        socPercent = soc,
        rangeM = range,
        motorRpm = vhal.rpm ?: native.motorRpm,
        outsideTempC = vhal.outsideC ?: native.outsideTempC,
        cabinTempC = vhal.cabinC ?: native.cabinTempC,
        setpointC = vhal.setpointC ?: native.setpointC,
        fanLevel = vhal.fan ?: native.fanLevel,
        acOn = vhal.acOn ?: native.acOn,
        tirePressureKpa = vhal.tireKpa ?: native.tirePressureKpa,
        fuelProfile = vhal.fuelProfile ?: native.fuelProfile,
        nightMode = vhal.nightMode ?: native.nightMode,
        quality = quality,
        sources = sources,
    )
}

private fun vhalOnly(native: VehicleSnapshot, vhal: VhalReading): VehicleSnapshot {
    val unsupported = List(SignalSlot.entries.size) { SignalQuality.Unsupported }
    val sources = List(SignalSlot.entries.size) { SignalSource.Vhal }
    fun q(value: Any?, quality: SignalQuality, slot: SignalSlot, dest: MutableList<SignalQuality>) {
        dest[slot.ordinal] = if (value == null) SignalQuality.Unsupported else quality
    }
    val quality = unsupported.toMutableList()
    q(vhal.speedMps, vhal.speedQuality, SignalSlot.Speed, quality)
    q(vhal.gear, vhal.gearQuality, SignalSlot.Gear, quality)
    q(vhal.socPercent, vhal.socQuality, SignalSlot.Soc, quality)
    q(vhal.rangeM, vhal.rangeQuality, SignalSlot.Range, quality)
    q(vhal.rpm, vhal.rpmQuality, SignalSlot.Rpm, quality)
    q(vhal.outsideC, vhal.outsideQuality, SignalSlot.Outside, quality)
    q(vhal.tireKpa, vhal.tireQuality, SignalSlot.Tires, quality)
    return native.copy(
        speedMps = vhal.speedMps ?: 0f,
        gear = vhal.gear ?: Gear.Park,
        socPercent = vhal.socPercent ?: 0f,
        rangeM = vhal.rangeM ?: 0f,
        motorRpm = vhal.rpm ?: 0f,
        powerKw = 0f,
        outsideTempC = vhal.outsideC ?: 0f,
        cabinTempC = vhal.cabinC ?: 0f,
        setpointC = vhal.setpointC ?: 0f,
        fanLevel = vhal.fan ?: 0,
        acOn = vhal.acOn ?: false,
        tirePressureKpa = vhal.tireKpa ?: List(4) { 0f },
        fuelProfile = vhal.fuelProfile ?: FuelProfile.Bev,
        nightMode = vhal.nightMode ?: true,
        quality = quality,
        sources = sources,
    )
}

private fun VehicleSnapshot.withSources(source: SignalSource): VehicleSnapshot =
    copy(sources = List(SignalSlot.entries.size) { source })

private inline fun overlay(
    vhalValue: Float?,
    vhalQuality: SignalQuality,
    fallback: Float,
    slot: SignalSlot,
    sources: MutableList<SignalSource>,
    quality: MutableList<SignalQuality>,
    nativeValue: () -> Float,
): Float {
    return if (vhalValue != null && vhalQuality == SignalQuality.Good) {
        sources[slot.ordinal] = SignalSource.Vhal
        quality[slot.ordinal] = SignalQuality.Good
        vhalValue
    } else {
        sources[slot.ordinal] = SignalSource.Simulated
        nativeValue()
    }
}
