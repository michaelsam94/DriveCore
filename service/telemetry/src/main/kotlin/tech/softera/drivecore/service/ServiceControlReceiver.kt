package tech.softera.drivecore.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ServiceControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP_SERVICE) {
            context.startService(Intent(context, TelemetryService::class.java).setAction(TelemetryService.ACTION_STOP))
        }
    }

    companion object {
        const val ACTION_STOP_SERVICE = "tech.softera.drivecore.ACTION_STOP_SERVICE"
    }
}
