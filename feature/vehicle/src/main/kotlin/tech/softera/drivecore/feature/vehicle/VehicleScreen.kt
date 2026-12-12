package tech.softera.drivecore.feature.vehicle

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.usecase.ObserveTireStatusUseCase
import javax.inject.Inject

@HiltViewModel
class VehicleViewModel @Inject constructor(tires: ObserveTireStatusUseCase) : ViewModel() {
    val snapshot = tires().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VehicleSnapshot.empty())
}

@Composable
fun VehicleScreen(viewModel: VehicleViewModel = hiltViewModel()) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    Column(Modifier.padding(Spacing.lg)) {
        Text("Tires")
        snapshot.tirePressureKpa.forEachIndexed { index, kpa ->
            Text("${listOf("FL", "FR", "RL", "RR")[index]}  ${kpa.toInt()} kPa")
        }
        Text("Cabin ${snapshot.cabinTempC.toInt()}°  set ${snapshot.setpointC.toInt()}°")
        Text("Outside ${snapshot.outsideTempC.toInt()}°  fan ${snapshot.fanLevel}  A/C ${if (snapshot.acOn) "on" else "off"}")
    }
}
