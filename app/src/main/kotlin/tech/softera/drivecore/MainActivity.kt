package tech.softera.drivecore

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import tech.softera.drivecore.designsystem.DriveCoreTheme
import tech.softera.drivecore.designsystem.Spacing
import tech.softera.drivecore.feature.alerts.AlertCenterScreen
import tech.softera.drivecore.feature.alerts.AlertDetailScreen
import tech.softera.drivecore.feature.bus.BusScreen
import tech.softera.drivecore.feature.dashboard.DashboardScreen
import tech.softera.drivecore.feature.sessions.SessionDetailScreen
import tech.softera.drivecore.feature.sessions.SessionsScreen
import tech.softera.drivecore.feature.settings.SettingsScreen
import tech.softera.drivecore.feature.simulator.SimulatorScreen
import tech.softera.drivecore.feature.vehicle.VehicleScreen

@Serializable data object DashboardRoute
@Serializable data object VehicleRoute
@Serializable data object AlertsRoute
@Serializable data class AlertDetailRoute(val alertId: String)
@Serializable data object BusRoute
@Serializable data object SimulatorRoute
@Serializable data object SessionsRoute
@Serializable data class SessionDetailRoute(val sessionId: String)
@Serializable data object SettingsRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var onNewDeepLink: ((Intent) -> Unit)? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        onNewDeepLink?.invoke(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { DriveCoreTheme { DriveCoreScaffold(onReady = { handler -> onNewDeepLink = handler }) } }
    }
}

@Composable
private fun DriveCoreScaffold(onReady: ((Intent) -> Unit) -> Unit) {
    val nav = rememberNavController()
    DisposableEffect(nav) {
        onReady { nav.handleDeepLink(it) }
        onDispose { onReady { } }
    }
    Row(Modifier.fillMaxSize()) {
        NavigationRail {
            listOf(
                DashboardRoute to "Drive",
                VehicleRoute to "Vehicle",
                AlertsRoute to "Alerts",
                BusRoute to "Bus",
                SimulatorRoute to "Sim",
                SessionsRoute to "Sessions",
            ).forEach { (route, label) ->
                NavigationRailItem(selected = false, onClick = { nav.navigateTop(route) }, icon = {}, label = { Text(label) })
            }
            NavigationRailItem(selected = false, onClick = { nav.navigateTop(SettingsRoute) }, icon = {}, label = { Text("Settings") })
        }
        NavHost(nav, startDestination = DashboardRoute, modifier = Modifier.weight(1f).padding(Spacing.sm)) {
            composable<DashboardRoute>(deepLinks = listOf(navDeepLink<DashboardRoute>(basePath = "drivecore://dashboard"))) { DashboardScreen() }
            composable<VehicleRoute> { VehicleScreen() }
            composable<AlertsRoute>(deepLinks = listOf(navDeepLink<AlertsRoute>(basePath = "drivecore://alerts"))) { AlertCenterScreen() }
            composable<AlertDetailRoute>(deepLinks = listOf(navDeepLink<AlertDetailRoute>(basePath = "drivecore://alerts"))) { entry ->
                AlertDetailScreen(entry.arguments?.getString("alertId") ?: "active")
            }
            composable<BusRoute> { BusScreen() }
            composable<SimulatorRoute> { SimulatorScreen() }
            composable<SessionsRoute> { SessionsScreen() }
            composable<SessionDetailRoute>(deepLinks = listOf(navDeepLink<SessionDetailRoute>(basePath = "drivecore://session"))) {
                SessionDetailScreen(it.arguments?.getString("sessionId") ?: "")
            }
            composable<SettingsRoute> { SettingsScreen(restricted = false) }
        }
    }
}

private fun NavHostController.navigateTop(route: Any) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
