package tech.softera.drivecore.telemetry

import tech.softera.drivecore.domain.model.AlertEvent
import tech.softera.drivecore.domain.model.AlertPhase
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.AlertType
import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.model.FuelProfile
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.ScenarioSample
import tech.softera.drivecore.domain.model.Severity
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SignalSource
import tech.softera.drivecore.domain.model.SignalSlot
import tech.softera.drivecore.domain.model.VehicleSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WireFormat {
    const val SNAPSHOT_BYTES = 136
    const val CAN_BYTES = 24
    const val ALERT_BYTES = 32
    const val POLICY_BYTES = 104
    const val SCENARIO_ROW_BYTES = 24
    const val CAN_OFF_TIMESTAMP = 0
    const val CAN_OFF_ID = 8
    const val CAN_OFF_DLC = 12
    const val CAN_OFF_FLAGS = 13
    const val CAN_OFF_DATA = 16
    const val SNAP_OFF_SEQUENCE = 0
    const val SNAP_OFF_SPEED = 16
    const val SNAP_OFF_GEAR = 24
    const val SNAP_OFF_SOC = 28
    const val ALERT_OFF_TYPE = 8
    const val ALERT_OFF_SEVERITY = 12
    const val ALERT_OFF_VALUE = 16
    const val LAYOUT_COUNT = 17

    fun decodeSnapshot(buffer: ByteBuffer): VehicleSnapshot {
        buffer.order(ByteOrder.nativeOrder())
        buffer.position(0)
        val sequence = buffer.getLong(0)
        val timestamp = buffer.getLong(8)
        val speed = buffer.getFloat(16)
        val limit = buffer.getFloat(20)
        val gear = gearFrom(buffer.getInt(24))
        val soc = buffer.getFloat(28)
        val range = buffer.getFloat(32)
        val power = buffer.getFloat(36)
        val rpm = buffer.getFloat(40)
        val longAccel = buffer.getFloat(44)
        val latAccel = buffer.getFloat(48)
        val volts = buffer.getFloat(52)
        val amps = buffer.getFloat(56)
        val packTemp = buffer.getFloat(60)
        val cabin = buffer.getFloat(64)
        val setpoint = buffer.getFloat(68)
        val outside = buffer.getFloat(72)
        val fan = buffer.get(76).toInt() and 0xFF
        val ac = buffer.get(77).toInt() != 0
        val belt = buffer.get(78).toInt() != 0
        val park = buffer.get(79).toInt() != 0
        val doors = List(4) { buffer.get(80 + it).toInt() != 0 }
        val pressures = List(4) { buffer.getFloat(84 + it * 4) }
        val temps = List(4) { buffer.getFloat(100 + it * 4) }
        val quality = List(SignalSlot.entries.size) { qualityFrom(buffer.get(116 + it).toInt() and 0xFF) }
        val fuel = if (buffer.get(132).toInt() == 1) FuelProfile.Ice else FuelProfile.Bev
        val night = buffer.get(133).toInt() != 0
        return VehicleSnapshot(
            sequence, timestamp, speed, limit, gear, soc, range, power, rpm, longAccel, latAccel,
            volts, amps, packTemp, cabin, setpoint, outside, fan, ac, belt, park, doors, pressures, temps,
            quality, fuel, night, List(SignalSlot.entries.size) { SignalSource.Simulated },
        )
    }

    fun decodeFrames(buffer: ByteBuffer, count: Int): List<CanFrame> {
        buffer.order(ByteOrder.nativeOrder())
        return List(count) { index ->
            val base = index * CAN_BYTES
            val flags = buffer.get(base + 13).toInt() and 0xFF
            val data = ByteArray(8)
            for (i in 0 until 8) data[i] = buffer.get(base + 16 + i)
            CanFrame(
                timestampNs = buffer.getLong(base),
                id = buffer.getInt(base + 8),
                dlc = buffer.get(base + 12).toInt() and 0xFF,
                extended = flags and 0x01 != 0,
                error = flags and 0x02 != 0,
                e2eFail = flags and 0x04 != 0,
                data = data,
            )
        }
    }

    fun decodeAlerts(buffer: ByteBuffer, count: Int): List<AlertEvent> {
        buffer.order(ByteOrder.nativeOrder())
        return List(count) { index ->
            val base = index * ALERT_BYTES
            AlertEvent(
                timestampNs = buffer.getLong(base),
                type = alertType(buffer.getInt(base + 8)),
                severity = severity(buffer.get(base + 12).toInt() and 0xFF),
                phase = if (buffer.get(base + 13).toInt() == 1) AlertPhase.Cleared else AlertPhase.Raised,
                aux = buffer.getShort(base + 14).toInt() and 0xFFFF,
                value = buffer.getFloat(base + 16),
                threshold = buffer.getFloat(base + 20),
            )
        }
    }

    fun encodePolicy(policy: AlertPolicy, buffer: ByteBuffer) {
        buffer.order(ByteOrder.nativeOrder())
        buffer.position(0)
        buffer.putFloat(policy.overspeedFactor)
        buffer.putFloat(policy.speedLimitMps)
        buffer.putFloat(policy.tireLowKpa)
        buffer.putFloat(policy.tireLowClearKpa)
        buffer.putFloat(policy.tireCriticalKpa)
        buffer.putFloat(policy.tireCriticalClearKpa)
        buffer.putFloat(policy.tireRapidKpaPerMin)
        buffer.putFloat(policy.socWarnPercent)
        buffer.putFloat(policy.socWarnClearPercent)
        buffer.putFloat(policy.socCritPercent)
        buffer.putFloat(policy.socCritClearPercent)
        buffer.putFloat(policy.battWarnC)
        buffer.putFloat(policy.battWarnClearC)
        buffer.putFloat(policy.battCritC)
        buffer.putFloat(policy.battCritClearC)
        buffer.putFloat(policy.harshBrakeMps2)
        buffer.putFloat(policy.doorRaiseMps)
        buffer.putFloat(policy.doorClearMps)
        buffer.putFloat(policy.beltRaiseMps)
        buffer.putInt(policy.overspeedRaiseMs)
        buffer.putInt(policy.overspeedClearMs)
        buffer.putInt(policy.harshBrakeMs)
        buffer.putInt(policy.e2eFailStreak)
        buffer.putInt(policy.e2eRecoverFrames)
        buffer.putInt(policy.signalLostFactor)
        buffer.putInt(policy.signalLostClearMs)
        buffer.flip()
    }

    fun encodeScenario(rows: List<ScenarioSample>, buffer: ByteBuffer) {
        buffer.order(ByteOrder.nativeOrder())
        buffer.position(0)
        rows.forEach { row ->
            buffer.putFloat(row.tSeconds)
            buffer.putFloat(row.speedKmh)
            buffer.putFloat(row.gradePct)
            buffer.putFloat(row.ambientC)
            buffer.putInt(row.gear.ordinal)
            buffer.putInt(row.events)
        }
        buffer.flip()
    }

    private fun gearFrom(value: Int) = Gear.entries.getOrElse(value) { Gear.Park }
    private fun qualityFrom(value: Int) = SignalQuality.entries.getOrElse(value) { SignalQuality.Invalid }
    private fun severity(value: Int) = Severity.entries.getOrElse(value) { Severity.Info }

    private fun alertType(value: Int) = when (value) {
        1 -> AlertType.Overspeed
        2 -> AlertType.TireLow
        3 -> AlertType.TireCritical
        4 -> AlertType.SocLow
        5 -> AlertType.SocCritical
        6 -> AlertType.BatteryWarn
        7 -> AlertType.BatteryCritical
        8 -> AlertType.HarshBrake
        9 -> AlertType.DoorOpenMoving
        10 -> AlertType.Seatbelt
        11 -> AlertType.SignalLost
        12 -> AlertType.E2eFailure
        else -> AlertType.E2eFailure
    }
}
