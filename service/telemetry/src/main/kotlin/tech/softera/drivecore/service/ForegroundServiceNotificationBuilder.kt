package tech.softera.drivecore.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.TaskStackBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class ForegroundServiceNotificationBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun build(title: String, body: String, stopLabel: String, deepLinkUri: Uri, extras: Bundle, channelId: String): Notification {
        val content = TaskStackBuilder.create(context)
            .addNextIntentWithParentStack(
                Intent(Intent.ACTION_VIEW, deepLinkUri, context, Class.forName("tech.softera.drivecore.MainActivity"))
                    .putExtras(extras)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
            .getPendingIntent(100, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)!!
        val stop = PendingIntent.getBroadcast(
            context,
            101,
            Intent(context, ServiceControlReceiver::class.java).setAction(ServiceControlReceiver.ACTION_STOP_SERVICE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(content)
            .addAction(android.R.drawable.ic_media_pause, stopLabel, stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
