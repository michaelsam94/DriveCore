package tech.softera.drivecore.common

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class DrainDispatcher

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class CarLooper

interface Clock {
    fun monotonicNs(): Long
    fun wallMillis(): Long
}

object SystemClock : Clock {
    override fun monotonicNs(): Long = System.nanoTime()
    override fun wallMillis(): Long = System.currentTimeMillis()
}
