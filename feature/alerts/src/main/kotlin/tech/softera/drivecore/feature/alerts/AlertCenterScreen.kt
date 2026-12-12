package tech.softera.drivecore.feature.alerts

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
import tech.softera.drivecore.designsystem.EmptyState
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.domain.model.AlertRecord
import tech.softera.drivecore.domain.usecase.GetAlertHistoryUseCase
import javax.inject.Inject

@HiltViewModel
class AlertCenterViewModel @Inject constructor(history: GetAlertHistoryUseCase) : ViewModel() {
    val history = history().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun AlertCenterScreen(viewModel: AlertCenterViewModel = hiltViewModel()) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    if (history.isEmpty()) {
        EmptyState("No alerts yet", "Critical conditions appear here and stay until they clear.")
    } else {
        Column(Modifier.padding(Spacing.lg)) {
            history.forEach { Text(it.line()) }
        }
    }
}

@Composable
fun AlertDetailScreen(alertId: String) {
    Column(Modifier.padding(Spacing.lg)) {
        Text("Alert $alertId")
        Text("DriveCore alerts are advisory. This is not an ISO 26262 component.")
    }
}

private fun AlertRecord.line() = "${type.name}  ${severity.name}  $value"
