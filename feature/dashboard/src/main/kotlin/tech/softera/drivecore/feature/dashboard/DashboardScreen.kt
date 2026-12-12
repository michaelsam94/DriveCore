package tech.softera.drivecore.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tech.softera.drivecore.designsystem.AlertBanner
import tech.softera.drivecore.designsystem.GearSelector
import tech.softera.drivecore.designsystem.PowerMeter
import tech.softera.drivecore.designsystem.SocRing
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.designsystem.SpeedGauge
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SignalSlot
import tech.softera.drivecore.domain.model.SpeedUnit
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.model.mpsToKmh
import tech.softera.drivecore.domain.model.mpsToMph
import tech.softera.drivecore.domain.usecase.ObserveDisplayUnitsUseCase
import tech.softera.drivecore.domain.usecase.ObserveVehicleSnapshotUseCase
import javax.inject.Inject
import kotlin.math.roundToInt

data class DashboardUiState(val unit: SpeedUnit)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    snapshots: ObserveVehicleSnapshotUseCase,
    units: ObserveDisplayUnitsUseCase,
) : ViewModel() {
    val snapshot: StateFlow<VehicleSnapshot> = snapshots()
    val uiState: StateFlow<DashboardUiState> = units().map { DashboardUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState(SpeedUnit.KilometersPerHour))
}

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val live = viewModel.snapshot.collectAsState()
    val unitLabel = if (state.unit == SpeedUnit.MilesPerHour) "MPH" else "KM/H"
    Column(Modifier.fillMaxSize().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        val banner = live.value.qualityOf(SignalSlot.Speed) == SignalQuality.Stale
        if (banner) AlertBanner("Signal stale", "A vehicle controller stopped reporting.", critical = false)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            SpeedGauge(
                speed = {
                    val mps = live.value.speedMps
                    if (state.unit == SpeedUnit.MilesPerHour) mps.mpsToMph() else mps.mpsToKmh()
                },
                limit = live.value.speedLimitMps.let { if (state.unit == SpeedUnit.MilesPerHour) it.mpsToMph() else it.mpsToKmh() },
                unit = unitLabel,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                GearSelector(live.value.gear.toLabel())
                PowerMeter(powerKw = { live.value.powerKw })
                SocRing({ live.value.socPercent }, "${(live.value.rangeM / 1000f).roundToInt()} km")
            }
        }
    }
}

private fun Gear.toLabel() = when (this) {
    Gear.Park -> "P"
    Gear.Reverse -> "R"
    Gear.Neutral -> "N"
    Gear.Drive -> "D"
}
