package tech.softera.drivecore

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.HandlerThread
import android.os.Looper
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import tech.softera.drivecore.car.CarServiceConnection
import tech.softera.drivecore.car.UxRestrictionsSource
import tech.softera.drivecore.car.VhalPropertySource
import tech.softera.drivecore.common.CarLooper
import tech.softera.drivecore.data.alerts.AlertRepositoryImpl
import tech.softera.drivecore.data.session.SessionRepositoryImpl
import tech.softera.drivecore.data.telemetry.TelemetryRepositoryImpl
import tech.softera.drivecore.domain.model.UserSettings
import tech.softera.drivecore.domain.repository.AlertRepository
import tech.softera.drivecore.domain.repository.DrivingRestrictionsRepository
import tech.softera.drivecore.domain.repository.LiveVehicleSignals
import tech.softera.drivecore.domain.repository.ScenarioCatalog
import tech.softera.drivecore.domain.repository.SessionRepository
import tech.softera.drivecore.domain.repository.SettingsRepository
import tech.softera.drivecore.domain.repository.TelemetryRepository
import tech.softera.drivecore.domain.repository.VehiclePropertyRepository
import tech.softera.drivecore.service.ExportWorker
import tech.softera.drivecore.service.SessionCompactionWorker
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltAndroidApp
class DriveCoreApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var startup: DriveCoreStartup

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        startup.start(this)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun telemetry(impl: TelemetryRepositoryImpl): TelemetryRepository
    @Binds @Singleton abstract fun sessions(impl: SessionRepositoryImpl): SessionRepository
    @Binds @Singleton abstract fun alerts(impl: AlertRepositoryImpl): AlertRepository
    @Binds @Singleton abstract fun restrictions(impl: RestrictionsRepository): DrivingRestrictionsRepository
    @Binds @Singleton abstract fun settings(impl: InMemorySettingsRepository): SettingsRepository
    @Binds @Singleton abstract fun vehicles(impl: VhalPropertySource): VehiclePropertyRepository
    @Binds @Singleton abstract fun liveSignals(impl: VhalPropertySource): LiveVehicleSignals
    @Binds @Singleton abstract fun scenarios(impl: AssetScenarioCatalog): ScenarioCatalog
}

@Module
@InstallIn(SingletonComponent::class)
object CarLooperModule {
    @Provides @Singleton @CarLooper
    fun looper(): Looper {
        val thread = HandlerThread("dc-car")
        thread.start()
        return thread.looper
    }
}

@Singleton
class RestrictionsRepository @Inject constructor(private val source: UxRestrictionsSource) : DrivingRestrictionsRepository {
    override val restrictions = source.restrictions
}

@Singleton
class InMemorySettingsRepository @Inject constructor() : SettingsRepository {
    private val state = MutableStateFlow(UserSettings())
    override val settings: Flow<UserSettings> = state
    override suspend fun update(transform: (UserSettings) -> UserSettings) { state.value = transform(state.value) }
}

@Singleton
class AssetScenarioCatalog @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : ScenarioCatalog {
    override suspend fun load(id: String): List<tech.softera.drivecore.domain.model.ScenarioSample> =
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            context.assets.open("scenarios/$id.csv").bufferedReader().use { reader ->
                reader.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("t_") }.map { line ->
                    val parts = line.split(",")
                    tech.softera.drivecore.domain.model.ScenarioSample(
                        tSeconds = parts[0].toFloat(),
                        speedKmh = parts[1].toFloat(),
                        gradePct = parts[3].toFloat(),
                        ambientC = parts[4].toFloat(),
                        gear = when (parts[2].trim()) {
                            "R" -> tech.softera.drivecore.domain.model.Gear.Reverse
                            "N" -> tech.softera.drivecore.domain.model.Gear.Neutral
                            "D" -> tech.softera.drivecore.domain.model.Gear.Drive
                            else -> tech.softera.drivecore.domain.model.Gear.Park
                        },
                        events = parts[5].trim().toInt(),
                    )
                }.toList()
            }
        }

    override fun ids() = listOf("urban", "highway", "tire_leak", "battery_thermal", "door_ajar")
}

@Singleton
class AlertRecorder @Inject constructor(
    private val telemetry: TelemetryRepository,
    private val alerts: AlertRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    fun start() {
        scope.launch { telemetry.alerts.collect { alerts.record(it, sessionId = null) } }
    }
}

@Singleton
class DriveCoreStartup @Inject constructor(
    private val telemetry: TelemetryRepository,
    private val alerts: AlertRecorder,
    @Suppress("unused") private val connection: CarServiceConnection,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start(app: Application) {
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("telemetry_service", "Telemetry", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel("alerts_critical", "Critical alerts", NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(NotificationChannel("alerts_warning", "Warnings", NotificationManager.IMPORTANCE_DEFAULT))
        alerts.start()
        scope.launch { telemetry.start() }
        val compaction = PeriodicWorkRequestBuilder<SessionCompactionWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork("session-compaction", ExistingPeriodicWorkPolicy.KEEP, compaction)
    }
}

@Suppress("unused")
class ExportScheduler @Inject constructor() {
    fun request(app: Application, sessionId: String) {
        val data = androidx.work.workDataOf("sessionId" to sessionId)
        val request = androidx.work.OneTimeWorkRequestBuilder<ExportWorker>().setInputData(data).build()
        WorkManager.getInstance(app).enqueue(request)
    }
}
