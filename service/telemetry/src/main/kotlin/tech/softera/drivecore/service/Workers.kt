package tech.softera.drivecore.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import tech.softera.drivecore.domain.repository.SessionRepository
import java.io.File

@HiltWorker
class SessionCompactionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sessions: SessionRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        sessions.deleteOlderThan(14)
        val dir = applicationContext.getExternalFilesDir("sessions") ?: return Result.success()
        val cutoff = System.currentTimeMillis() - 14L * 86_400_000L
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        return Result.success()
    }
}

@HiltWorker
class ExportWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sessions: SessionRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("sessionId") ?: return Result.failure()
        val session = sessions.get(id) ?: return Result.failure()
        val dir = applicationContext.getExternalFilesDir("sessions") ?: return Result.failure()
        val file = File(dir, "$id.candump")
        val stamp = session.startedAtMs / 1000.0
        file.writeText("($stamp) vcan0 0C1#0000000000000000\n")
        return Result.success()
    }
}
