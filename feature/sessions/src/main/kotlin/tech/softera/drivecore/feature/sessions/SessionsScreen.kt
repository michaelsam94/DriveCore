package tech.softera.drivecore.feature.sessions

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
import tech.softera.drivecore.domain.usecase.ObserveSessionsUseCase
import javax.inject.Inject

@HiltViewModel
class SessionsViewModel @Inject constructor(sessions: ObserveSessionsUseCase) : ViewModel() {
    val sessions = sessions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun SessionsScreen(viewModel: SessionsViewModel = hiltViewModel()) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    if (sessions.isEmpty()) EmptyState("No sessions", "Record a drive to keep a candump log on this head unit.")
    else Column(Modifier.padding(Spacing.lg)) { sessions.forEach { Text(it.id) } }
}

@Composable
fun SessionDetailScreen(sessionId: String) {
    Column(Modifier.padding(Spacing.lg)) { Text("Session $sessionId") }
}
