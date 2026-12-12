package tech.softera.drivecore.telemetry

import android.util.Log
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

internal class NativeEngine private constructor(private var handle: Long) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val cleanable = cleaner.register(this, Reaper(handle, closed))

    fun start() = nativeStart(handle)
    fun stop() = nativeStop(handle)
    fun loadScenario(packed: ByteBuffer, rows: Int): Int = nativeLoadScenario(handle, packed, rows)
    fun setExternalInputs(speedMps: Float, gear: Int) = nativeSetExternalInputs(handle, speedMps, gear)
    fun clearExternalInputs() = nativeClearExternalInputs(handle)
    fun setRunMode(mode: Int) = nativeSetRunMode(handle, mode)
    fun setAlertPolicy(policy: ByteBuffer): Int = nativeSetAlertPolicy(handle, policy)
    fun setClimate(setpoint: Float, fan: Int, acOn: Int) = nativeSetClimate(handle, setpoint, fan, acOn)
    fun injectFault(type: Int, param: Float) = nativeInjectFault(handle, type, param)
    fun setMonitorAttached(attached: Boolean) = nativeSetMonitorAttached(handle, attached)
    fun readSnapshot(dst: ByteBuffer): Long = nativeReadSnapshot(handle, dst)
    fun drainFrames(dst: ByteBuffer, max: Int): Int = nativeDrainFrames(handle, dst, max)
    fun drainAlerts(dst: ByteBuffer, max: Int): Int = nativeDrainAlerts(handle, dst, max)
    fun drainLogs(dst: ByteBuffer, max: Int): Int = nativeDrainLogs(handle, dst, max)
    fun readStats(dst: LongArray) = nativeReadStats(handle, dst)

    override fun close() {
        if (closed.compareAndSet(false, true) && handle != 0L) {
            nativeDestroy(handle)
            handle = 0L
        }
        cleanable.clean()
    }

    private external fun nativeStart(handle: Long)
    private external fun nativeStop(handle: Long)
    private external fun nativeLoadScenario(handle: Long, packed: ByteBuffer, rows: Int): Int
    private external fun nativeSetExternalInputs(handle: Long, speedMps: Float, gear: Int)
    private external fun nativeClearExternalInputs(handle: Long)
    private external fun nativeSetRunMode(handle: Long, mode: Int)
    private external fun nativeSetAlertPolicy(handle: Long, policy: ByteBuffer): Int
    private external fun nativeSetClimate(handle: Long, setpoint: Float, fan: Int, acOn: Int)
    private external fun nativeInjectFault(handle: Long, type: Int, param: Float)
    private external fun nativeSetMonitorAttached(handle: Long, attached: Boolean)
    private external fun nativeReadSnapshot(handle: Long, dst: ByteBuffer): Long
    private external fun nativeDrainFrames(handle: Long, dst: ByteBuffer, max: Int): Int
    private external fun nativeDrainAlerts(handle: Long, dst: ByteBuffer, max: Int): Int
    private external fun nativeDrainLogs(handle: Long, dst: ByteBuffer, max: Int): Int
    private external fun nativeReadStats(handle: Long, dst: LongArray)

    companion object {
        init {
            System.loadLibrary("drivecore_jni")
        }

        private val cleaner = java.lang.ref.Cleaner.create()

        fun create(seed: Long): NativeEngine = NativeEngine(nativeCreate(seed))

        fun wireLayout(dst: IntArray) = nativeWireLayout(dst)

        @JvmStatic private external fun nativeCreate(seed: Long): Long
        @JvmStatic private external fun nativeDestroy(handle: Long)
        @JvmStatic private external fun nativeWireLayout(dst: IntArray)
    }

    private class Reaper(private val handle: Long, private val closed: AtomicBoolean) : Runnable {
        override fun run() {
            if (closed.compareAndSet(false, true)) {
                Log.w(TAG, "NativeEngine was leaked and is being closed by the Cleaner")
                nativeDestroy(handle)
            }
        }
    }
}

private const val TAG = "NativeEngine"
