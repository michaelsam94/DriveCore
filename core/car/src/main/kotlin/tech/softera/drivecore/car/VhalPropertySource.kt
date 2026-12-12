package tech.softera.drivecore.car

import android.car.FuelType
import android.car.VehicleAreaSeat
import android.car.VehicleAreaWheel
import android.car.VehicleGear
import android.car.VehiclePropertyIds
import android.car.VehicleUnit
import android.car.hardware.CarPropertyConfig
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.softera.drivecore.domain.model.DriverSide
import tech.softera.drivecore.domain.model.FuelProfile
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.PropertyObservation
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SpeedUnit
import tech.softera.drivecore.domain.model.VehiclePropertyInfo
import tech.softera.drivecore.domain.model.VhalReading
import tech.softera.drivecore.domain.repository.LiveVehicleSignals
import tech.softera.drivecore.domain.repository.VehiclePropertyRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VhalPropertySource @Inject constructor(
    private val connection: CarServiceConnection,
) : VehiclePropertyRepository, LiveVehicleSignals {
    private val _reading = MutableStateFlow(VhalReading())
    override val reading: StateFlow<VhalReading> = _reading.asStateFlow()
    private val callbacks = mutableListOf<CarPropertyManager.CarPropertyEventCallback>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var capacityWh: Float = 0f
    private var levelWh: Float? = null

    init {
        scope.launch {
            connection.state.collect { state ->
                if (state is CarConnectionState.Connected) attach()
            }
        }
    }

    fun attach() {
        val manager = connection.propertyManager() ?: return
        detach(manager)
        capacityWh = readFloat(manager, VehiclePropertyIds.INFO_EV_BATTERY_CAPACITY, 0) ?: 0f
        subscribe(manager, VehiclePropertyIds.PERF_VEHICLE_SPEED, 10f) { value ->
            _reading.update { it.copy(speedMps = asFloat(value.value), speedQuality = qualityOf(value)) }
        }
        subscribe(manager, VehiclePropertyIds.GEAR_SELECTION, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            val bits = value.value as? Int
            _reading.update { it.copy(gear = bits?.let(::gearFromBits), gearQuality = qualityOf(value)) }
        }
        subscribe(manager, VehiclePropertyIds.EV_BATTERY_LEVEL, 1f) { value ->
            levelWh = asFloat(value.value)
            publishSoc(qualityOf(value))
        }
        subscribe(manager, VehiclePropertyIds.RANGE_REMAINING, 1f) { value ->
            _reading.update { it.copy(rangeM = asFloat(value.value), rangeQuality = qualityOf(value)) }
        }
        subscribe(manager, VehiclePropertyIds.ENGINE_RPM, 1f) { value ->
            _reading.update { it.copy(rpm = asFloat(value.value), rpmQuality = qualityOf(value)) }
        }
        subscribe(manager, VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            _reading.update { it.copy(outsideC = asFloat(value.value), outsideQuality = qualityOf(value)) }
        }
        subscribe(manager, VehiclePropertyIds.NIGHT_MODE, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            _reading.update { it.copy(nightMode = value.value as? Boolean) }
        }
        subscribe(manager, VehiclePropertyIds.INFO_FUEL_TYPE, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            _reading.update { it.copy(fuelProfile = fuelOf(value.value)) }
        }
        subscribe(manager, VehiclePropertyIds.VEHICLE_SPEED_DISPLAY_UNITS, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            val unit = (value.value as? Int)?.let { if (it == VehicleUnit.MILES_PER_HOUR) SpeedUnit.MilesPerHour else SpeedUnit.KilometersPerHour }
            _reading.update { it.copy(speedUnit = unit) }
        }
        subscribeFirstArea(manager, VehiclePropertyIds.HVAC_TEMPERATURE_CURRENT) { raw ->
            _reading.update { it.copy(cabinC = asFloat(raw)) }
        }
        subscribeFirstArea(manager, VehiclePropertyIds.HVAC_TEMPERATURE_SET) { raw ->
            _reading.update { it.copy(setpointC = asFloat(raw)) }
        }
        subscribeFirstArea(manager, VehiclePropertyIds.HVAC_FAN_SPEED) { raw ->
            _reading.update { it.copy(fan = (raw as? Int) ?: asFloat(raw)?.toInt()) }
        }
        subscribeFirstArea(manager, VehiclePropertyIds.HVAC_AC_ON) { raw ->
            _reading.update { it.copy(acOn = raw as? Boolean) }
        }
        subscribeTires(manager)
    }

    override fun listProperties(): Flow<List<VehiclePropertyInfo>> = callbackFlow {
        val manager = connection.propertyManager()
        if (manager == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val rows = manager.propertyList.map { config -> describe(config, manager) }
        trySend(rows)
        awaitClose { }
    }

    override fun observe(propertyId: Int, areaId: Int, rateHz: Float): Flow<PropertyObservation> = callbackFlow {
        val manager = connection.propertyManager()
        val config = try {
            manager?.getCarPropertyConfig(propertyId)
        } catch (error: SecurityException) {
            trySend(denied(propertyId, areaId, error))
            awaitClose { }
            return@callbackFlow
        }
        if (manager == null || config == null) {
            trySend(PropertyObservation(propertyId, areaId, SignalQuality.Unsupported, "Not supported by this vehicle", 0))
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : CarPropertyManager.CarPropertyEventCallback {
            override fun onChangeEvent(value: CarPropertyValue<*>) {
                if (areaId != 0 && value.areaId != areaId) return
                trySend(observation(value))
            }

            override fun onErrorEvent(propId: Int, zone: Int) {
                trySend(PropertyObservation(propId, zone, SignalQuality.Invalid, "Error", 0))
            }
        }
        try {
            manager.registerCallback(callback, propertyId, sampleRate(config, rateHz))
        } catch (error: SecurityException) {
            trySend(denied(propertyId, areaId, error))
        }
        awaitClose { manager.unregisterCallback(callback, propertyId) }
    }

    override suspend fun readDriverSeat(): Int? {
        val seat = readInt(connection.propertyManager(), VehiclePropertyIds.INFO_DRIVER_SEAT, 0) ?: return null
        return seat
    }

    fun driverSide(): DriverSide? {
        val seat = readInt(connection.propertyManager(), VehiclePropertyIds.INFO_DRIVER_SEAT, 0) ?: return null
        return if (seat == VehicleAreaSeat.SEAT_ROW_1_RIGHT) DriverSide.Right else DriverSide.Left
    }

    override suspend fun readFuelProfile(): FuelProfile? = _reading.value.fuelProfile

    private fun subscribe(manager: CarPropertyManager, propertyId: Int, rateHz: Float, onValue: (CarPropertyValue<*>) -> Unit) {
        val config = try {
            manager.getCarPropertyConfig(propertyId)
        } catch (_: SecurityException) {
            null
        } ?: return
        val callback = object : CarPropertyManager.CarPropertyEventCallback {
            override fun onChangeEvent(value: CarPropertyValue<*>) = onValue(value)
            override fun onErrorEvent(propId: Int, zone: Int) = Unit
        }
        callbacks += callback
        try {
            manager.registerCallback(callback, propertyId, sampleRate(config, rateHz))
        } catch (_: SecurityException) {
            callbacks.remove(callback)
        }
    }

    private fun subscribeFirstArea(manager: CarPropertyManager, propertyId: Int, onRaw: (Any?) -> Unit) {
        val config = try {
            manager.getCarPropertyConfig(propertyId)
        } catch (_: SecurityException) {
            null
        } ?: return
        val area = config.areaIds.firstOrNull() ?: 0
        subscribe(manager, propertyId, CarPropertyManager.SENSOR_RATE_ONCHANGE) { value ->
            if (value.areaId == area || area == 0) onRaw(value.value)
        }
    }

    private fun subscribeTires(manager: CarPropertyManager) {
        val config = try {
            manager.getCarPropertyConfig(VehiclePropertyIds.TIRE_PRESSURE)
        } catch (_: SecurityException) {
            null
        } ?: return
        val order = listOf(
            VehicleAreaWheel.WHEEL_LEFT_FRONT,
            VehicleAreaWheel.WHEEL_RIGHT_FRONT,
            VehicleAreaWheel.WHEEL_LEFT_REAR,
            VehicleAreaWheel.WHEEL_RIGHT_REAR,
        )
        val known = config.areaIds.toSet()
        subscribe(manager, VehiclePropertyIds.TIRE_PRESSURE, 1f) { value ->
            val kpa = asFloat(value.value) ?: return@subscribe
            _reading.update { current ->
                val pressures = (current.tireKpa ?: List(4) { 0f }).toMutableList()
                val index = order.indexOf(value.areaId)
                if (index >= 0 && known.contains(value.areaId)) pressures[index] = kpa
                current.copy(tireKpa = pressures, tireQuality = qualityOf(value))
            }
        }
    }

    private fun publishSoc(quality: SignalQuality) {
        val level = levelWh ?: return
        val percent = if (capacityWh > 0f) (level / capacityWh) * 100f else null
        _reading.update { it.copy(socPercent = percent, socQuality = if (percent == null) SignalQuality.Unsupported else quality) }
    }

    private fun detach(manager: CarPropertyManager) {
        callbacks.forEach { manager.unregisterCallback(it) }
        callbacks.clear()
    }

    private fun describe(config: CarPropertyConfig<*>, manager: CarPropertyManager): VehiclePropertyInfo {
        val permission = try {
            manager.getProperty<Any>(config.propertyId, config.areaIds.firstOrNull() ?: 0)
            null
        } catch (_: SecurityException) {
            "Permission required"
        } catch (_: RuntimeException) {
            null
        }
        return VehiclePropertyInfo(
            id = config.propertyId,
            name = "0x${config.propertyId.toUInt().toString(16)}",
            access = accessName(config.access),
            changeMode = changeName(config.changeMode),
            areaIds = config.areaIds.toList(),
            minSampleHz = config.minSampleRate,
            maxSampleHz = config.maxSampleRate,
            permissionHint = permission,
        )
    }

    private fun sampleRate(config: CarPropertyConfig<*>, requested: Float): Float {
        if (config.changeMode != CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_CONTINUOUS) {
            return CarPropertyManager.SENSOR_RATE_ONCHANGE
        }
        val max = config.maxSampleRate.coerceAtLeast(config.minSampleRate)
        return requested.coerceIn(config.minSampleRate, max)
    }

    private fun observation(value: CarPropertyValue<*>) = PropertyObservation(
        propertyId = value.propertyId,
        areaId = value.areaId,
        status = qualityOf(value),
        valueText = value.value?.toString() ?: "—",
        timestampNs = value.timestamp,
    )

    private fun denied(propertyId: Int, areaId: Int, error: SecurityException) = PropertyObservation(
        propertyId, areaId, SignalQuality.Unsupported, "Permission required: ${error.message ?: "restricted"}", 0,
    )

    private fun qualityOf(value: CarPropertyValue<*>): SignalQuality = when (value.status) {
        CarPropertyValue.STATUS_AVAILABLE -> SignalQuality.Good
        CarPropertyValue.STATUS_UNAVAILABLE -> SignalQuality.Stale
        else -> SignalQuality.Invalid
    }

    private fun readFloat(manager: CarPropertyManager?, propertyId: Int, areaId: Int): Float? =
        try {
            asFloat(manager?.getProperty<Any>(propertyId, areaId)?.value)
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }

    private fun readInt(manager: CarPropertyManager?, propertyId: Int, areaId: Int): Int? =
        try {
            manager?.getProperty<Any>(propertyId, areaId)?.value as? Int
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }

    private fun asFloat(value: Any?): Float? = when (value) {
        is Float -> value
        is Double -> value.toFloat()
        is Int -> value.toFloat()
        is Long -> value.toFloat()
        else -> null
    }

    private fun gearFromBits(bits: Int): Gear = when {
        bits and VehicleGear.GEAR_REVERSE != 0 -> Gear.Reverse
        bits and VehicleGear.GEAR_NEUTRAL != 0 -> Gear.Neutral
        bits and VehicleGear.GEAR_DRIVE != 0 -> Gear.Drive
        bits and VehicleGear.GEAR_PARK != 0 -> Gear.Park
        else -> Gear.Park
    }

    private fun fuelOf(value: Any?): FuelProfile? {
        val electric = when (value) {
            is Int -> value == FuelType.ELECTRIC
            is IntArray -> value.contains(FuelType.ELECTRIC)
            is Array<*> -> value.any { it == FuelType.ELECTRIC }
            else -> return null
        }
        return if (electric) FuelProfile.Bev else FuelProfile.Ice
    }

    private fun accessName(access: Int) = when (access) {
        CarPropertyConfig.VEHICLE_PROPERTY_ACCESS_READ -> "read"
        CarPropertyConfig.VEHICLE_PROPERTY_ACCESS_WRITE -> "write"
        CarPropertyConfig.VEHICLE_PROPERTY_ACCESS_READ_WRITE -> "read-write"
        else -> "none"
    }

    private fun changeName(mode: Int) = when (mode) {
        CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_CONTINUOUS -> "continuous"
        CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_ONCHANGE -> "on-change"
        else -> "static"
    }
}
