package tech.softera.drivecore.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tech.softera.drivecore.designsystem.ParkedOnlyCard
import tech.softera.drivecore.designsystem.Spacing

@Composable
fun SettingsScreen(restricted: Boolean) {
    if (restricted) {
        ParkedOnlyCard("Units, thresholds and driver-side settings change only while parked.")
    } else {
        Column(Modifier.padding(Spacing.lg)) {
            Text("DriveCore")
            Text("Simulator and demonstrator. Not an ISO 26262-qualified component. Alerts are advisory.")
            Text("No network permission. Telemetry stays on this head unit.")
        }
    }
}
