package com.example.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object VaultNotificationHelper {
    private const val CHANNEL_SECURITY = "noir_vault_security"
    private const val CHANNEL_SYNC = "noir_vault_sync"
    private const val CHANNEL_COLLAB = "noir_vault_collab"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_SECURITY,
                    "Security & Recovery Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Authentication, Master Password, and Emergency Access alerts" },
                NotificationChannel(
                    CHANNEL_COLLAB,
                    "Shared Vaults & Invitations",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Shared vault invitations and member activity" },
                NotificationChannel(
                    CHANNEL_SYNC,
                    "Cloud Synchronization",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Encrypted cloud synchronization status" }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun postNotification(
        context: Context,
        channelType: String,
        title: String,
        body: String,
        notificationId: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val channelId = when (channelType) {
            "SECURITY" -> CHANNEL_SECURITY
            "COLLAB" -> CHANNEL_COLLAB
            else -> CHANNEL_SYNC
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(
                if (channelType == "SECURITY") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
        }
    }
}
