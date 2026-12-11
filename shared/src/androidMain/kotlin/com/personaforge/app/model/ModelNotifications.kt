package com.personaforge.app.model

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ForegroundInfo

object ModelNotifications {
    const val CHANNEL_ID = "model-downloads"
    private const val NOTIFICATION_ID = 41

    fun progress(context: Context, modelName: String, percent: Int): ForegroundInfo {
        ensureChannel(context)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setContentTitle("Downloading $modelName")
            .setProgress(100, percent.coerceIn(0, 100), false)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Model downloads", NotificationManager.IMPORTANCE_LOW),
        )
    }
}
