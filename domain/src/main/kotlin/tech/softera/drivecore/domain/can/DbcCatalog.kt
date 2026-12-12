package tech.softera.drivecore.domain.can

import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.model.DecodedSignal
import kotlin.math.round

object DbcCatalog {
    fun decode(frame: CanFrame): List<DecodedSignal> = when (frame.id) {
        0x0C1 -> listOf(
            signal("VehicleSpeed", unpack(frame.data, 0, 16, true, false, 0.01, 0.0), "km/h"),
            signal("MotorRpm", unpack(frame.data, 16, 16, true, true, 1.0, 0.0), "rpm"),
            signal("Gear", unpack(frame.data, 32, 4, true, false, 1.0, 0.0), ""),
            signal("AccelPedal", unpack(frame.data, 36, 8, true, false, 0.4, 0.0), "%"),
            signal("BrakePressed", unpack(frame.data, 44, 1, true, false, 1.0, 0.0), ""),
            signal("AliveCtr", unpack(frame.data, 48, 4, true, false, 1.0, 0.0), ""),
        )
        0x110 -> listOf(
            signal("LongAccel", unpack(frame.data, 0, 16, true, true, 0.01, 0.0), "m/s²"),
            signal("LatAccel", unpack(frame.data, 16, 16, true, true, 0.01, 0.0), "m/s²"),
        )
        0x1A0 -> listOf(
            signal("SoC", unpack(frame.data, 0, 10, true, false, 0.1, 0.0), "%"),
            signal("PackVoltage", unpack(frame.data, 10, 16, true, false, 0.1, 0.0), "V"),
            signal("PackCurrent", unpack(frame.data, 26, 16, true, true, 0.1, 0.0), "A"),
            signal("PackTemp", unpack(frame.data, 42, 8, true, false, 1.0, -40.0), "°C"),
        )
        0x2F0 -> listOf(
            signal("CabinTemp", unpack(frame.data, 0, 8, true, false, 0.5, -40.0), "°C"),
            signal("Setpoint", unpack(frame.data, 8, 8, true, false, 0.5, -40.0), "°C"),
            signal("FanLevel", unpack(frame.data, 16, 4, true, false, 1.0, 0.0), ""),
            signal("AcOn", unpack(frame.data, 20, 1, true, false, 1.0, 0.0), ""),
        )
        0x3B0 -> listOf("FL", "FR", "RL", "RR").flatMapIndexed { index, name ->
            listOf(
                signal("Pressure$name", unpack(frame.data, index * 8, 8, true, false, 2.0, 0.0), "kPa"),
                signal("Temp$name", unpack(frame.data, 32 + index * 8, 8, true, false, 1.0, -40.0), "°C"),
            )
        }
        0x400 -> listOf(
            signal("DoorFL", unpack(frame.data, 0, 1, true, false, 1.0, 0.0), ""),
            signal("DoorFR", unpack(frame.data, 1, 1, true, false, 1.0, 0.0), ""),
            signal("DoorRL", unpack(frame.data, 2, 1, true, false, 1.0, 0.0), ""),
            signal("DoorRR", unpack(frame.data, 3, 1, true, false, 1.0, 0.0), ""),
            signal("DriverBelt", unpack(frame.data, 4, 1, true, false, 1.0, 0.0), ""),
            signal("ParkBrake", unpack(frame.data, 5, 1, true, false, 1.0, 0.0), ""),
        )
        else -> emptyList()
    }

    private fun signal(name: String, value: Double, unit: String) = DecodedSignal(name, value, unit)

    internal fun unpack(
        data: ByteArray,
        start: Int,
        length: Int,
        intel: Boolean,
        signed: Boolean,
        factor: Double,
        offset: Double,
    ): Double {
        if (data.size < 8 || length <= 0) return 0.0
        var bits = 0L
        if (intel) {
            for (i in 0 until length) {
                val bit = start + i
                if (bit in 0..63 && bitSet(data, bit)) bits = bits or (1L shl i)
            }
        } else {
            var bit = start
            for (i in length - 1 downTo 0) {
                if (bit in 0..63 && bitSet(data, bit)) bits = bits or (1L shl i)
                bit = if (bit % 8 == 0) bit + 15 else bit - 1
            }
        }
        var raw = bits
        if (signed && length < 64 && (bits and (1L shl (length - 1))) != 0L) {
            raw = bits or (1L shl length).inv()
        }
        return raw * factor + offset
    }

    private fun bitSet(data: ByteArray, bit: Int): Boolean {
        val value = data[bit / 8].toInt() and 0xFF
        return value and (1 shl (bit % 8)) != 0
    }
}

fun roundToFactor(value: Double): Double = round(value * 1000.0) / 1000.0
