package tech.softera.drivecore.feature.simulator

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.domain.model.FaultKind
import tech.softera.drivecore.domain.usecase.InjectFaultUseCase
import tech.softera.drivecore.domain.usecase.ObserveEngineHealthUseCase
import tech.softera.drivecore.domain.usecase.StartSimulationUseCase
import tech.softera.drivecore.domain.usecase.StopSimulationUseCase
import javax.inject.Inject

@HiltViewModel
class SimulatorViewModel @Inject constructor(
    health: ObserveEngineHealthUseCase,
    private val start: StartSimulationUseCase,
    private val stop: StopSimulationUseCase,
    private val faults: InjectFaultUseCase,
) : ViewModel() {
    val health = health().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), tech.softera.drivecore.domain.model.EngineHealth(0, 0, 0, 0, 0f, 0f, 0, 0, 0f, 0, 0))
    fun startSim() = viewModelScope.launch { start() }
    fun stopSim() = viewModelScope.launch { stop() }
    fun leak() = viewModelScope.launch { faults(FaultKind.EcuSilent, 4f) }
}

@Composable
fun SimulatorScreen(viewModel: SimulatorViewModel = hiltViewModel()) {
    val health by viewModel.health.collectAsStateWithLifecycle()
    Column(Modifier.padding(Spacing.lg)) {
        Text("Tick p50 ${health.tickP50Us} µs   p99 ${health.tickP99Us} µs   max ${health.tickMaxUs} µs")
        Text("Drops ${health.droppedFrames}   heap ${health.nativeHeapBytes}")
        Button(onClick = viewModel::startSim) { Text("Start simulation") }
        Button(onClick = viewModel::stopSim) { Text("Stop simulation") }
        Button(onClick = viewModel::leak) { Text("Silence TPMS") }
    }
}
