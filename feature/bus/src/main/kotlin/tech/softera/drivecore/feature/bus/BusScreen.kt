package tech.softera.drivecore.feature.bus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import tech.softera.drivecore.designsystem.ParkedOnlyCard
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.domain.model.CanFrame
import tech.softera.drivecore.domain.usecase.DecodeFrameUseCase
import tech.softera.drivecore.domain.usecase.ObserveCanFramesUseCase
import tech.softera.drivecore.domain.usecase.ObserveRestrictionsUseCase
import javax.inject.Inject

@HiltViewModel
class BusViewModel @Inject constructor(
    private val frames: ObserveCanFramesUseCase,
    private val decode: DecodeFrameUseCase,
    restrictions: ObserveRestrictionsUseCase,
) : ViewModel() {
    val restricted = restrictions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), tech.softera.drivecore.domain.model.DrivingRestrictions.Parked)
    val latest = frames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun decoded(frame: CanFrame) = decode(frame)
    fun attach() = viewModelScope.launch { frames.attach() }
    fun detach() = viewModelScope.launch { frames.detach() }
}

@Composable
fun BusScreen(viewModel: BusViewModel = hiltViewModel()) {
    val restricted by viewModel.restricted.collectAsStateWithLifecycle()
    val frames by viewModel.latest.collectAsStateWithLifecycle()
    LaunchedEffect(restricted.requiresDistractionOptimization) {
        if (restricted.requiresDistractionOptimization) viewModel.detach() else viewModel.attach()
    }
    if (restricted.requiresDistractionOptimization) {
        ParkedOnlyCard("The CAN monitor and VHAL inspector are engineering tools.")
    } else {
        Column(Modifier.padding(Spacing.lg)) {
            if (frames.isEmpty()) Text("No frames: the engine is stopped. Start simulation.")
            frames.take(12).forEach { frame ->
                Text("%03X  dlc %d".format(frame.id, frame.dlc))
            }
        }
    }
}
