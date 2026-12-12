package tech.softera.drivecore.telemetry

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import tech.softera.drivecore.common.DrainDispatcher
import java.util.concurrent.Executors
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object NativeEngineModule {
    @Provides
    @Singleton
    internal fun engine(): NativeEngine = NativeEngine.create(0xD81CE)

    @Provides
    @Singleton
    @DrainDispatcher
    fun drainDispatcher(): CoroutineDispatcher =
        Executors.newSingleThreadExecutor { Thread(it, "dc-drain") }.asCoroutineDispatcher()
}
