package tech.softera.drivecore.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.car.Car
import android.car.drivingstate.CarUxRestrictionsManager
import android.car.hardware.property.CarPropertyManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tech.softera.drivecore.common.CarLooper
import tech.softera.drivecore.domain.model.DrivingRestrictions
import tech.softera.drivecore.domain.policy.mapUxRestrictions
import javax.inject.Inject
import javax.inject.Singleton

sealed interface CarConnectionState {
    data object Connecting : CarConnectionState
    data class Connected(val car: Car) : CarConnectionState
    data object Disconnected : CarConnectionState
}

@Singleton
class CarServiceConnection @Inject constructor(
    @ApplicationContext private val context: Context,
    @CarLooper looper: Looper,
) {
    private val _state = MutableStateFlow<CarConnectionState>(CarConnectionState.Connecting)
    val state: StateFlow<CarConnectionState> = _state.asStateFlow()
    private var car: Car? = null

    init {
        try {
            car = Car.createCar(
                context,
                Handler(looper),
                Car.CAR_WAIT_TIMEOUT_WAIT_FOREVER,
            ) { created, ready ->
                if (!ready) {
                    car = null
                    _state.value = CarConnectionState.Disconnected
                    return@createCar
                }
                car = created
                _state.value = CarConnectionState.Connected(created)
            }
        } catch (_: RuntimeException) {
            car = null
            _state.value = CarConnectionState.Disconnected
        }
    }

    fun propertyManager(): CarPropertyManager? {
        val connected = car ?: return null
        return connected.getCarManager(Car.PROPERTY_SERVICE) as? CarPropertyManager
    }

    fun uxManager(): CarUxRestrictionsManager? {
        val connected = car ?: return null
        return connected.getCarManager(Car.CAR_UX_RESTRICTION_SERVICE) as? CarUxRestrictionsManager
    }
}

@Singleton
class UxRestrictionsSource @Inject constructor(private val connection: CarServiceConnection) {
    private val _restrictions = MutableStateFlow(DrivingRestrictions.Parked)
    val restrictions: StateFlow<DrivingRestrictions> = _restrictions.asStateFlow()
    private var listener: CarUxRestrictionsManager.OnUxRestrictionsChangedListener? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        scope.launch {
            connection.state.collect { state ->
                if (state is CarConnectionState.Connected) start()
            }
        }
    }

    fun start() {
        val manager = connection.uxManager() ?: return
        val current = manager.currentCarUxRestrictions
        if (current != null) publish(current)
        val created = CarUxRestrictionsManager.OnUxRestrictionsChangedListener { publish(it) }
        listener = created
        manager.registerListener(created)
    }

    private fun publish(value: android.car.drivingstate.CarUxRestrictions) {
        _restrictions.value = mapUxRestrictions(
            activeRestrictions = value.activeRestrictions,
            requiresDistractionOptimization = value.isRequiresDistractionOptimization,
            maxContentItems = value.maxCumulativeContentItems,
            maxStringLength = value.maxRestrictedStringLength,
        )
    }
}
