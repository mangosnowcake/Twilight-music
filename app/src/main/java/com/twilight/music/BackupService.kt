package com.twilight.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import com.twilight.music.data.AppLanguage
import com.twilight.music.data.BackupState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Shows the progress of a long export or import in a notification, so it can finish in the background. */
class BackupService : Service() {
    private var watching: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val texts = AppLanguage.localized(this)
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, texts.getString(R.string.backup), NotificationManager.IMPORTANCE_LOW))
        val backup = container.backup
        startForeground(ID, notification(backup.state.value as? BackupState.Working), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "twilight:backup").apply { acquire(3 * 60 * 60 * 1000L) }
        }
        watching?.cancel()
        watching = container.appScope.launch {
            backup.state.collect { state ->
                if (state is BackupState.Working) manager.notify(ID, notification(state)) else stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(state: BackupState.Working?): Notification {
        val texts = AppLanguage.localized(this)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.widget_note)
            .setContentTitle(texts.getString(if (state?.importing == true) R.string.importing else R.string.exporting))
            .setProgress(100, state?.percent ?: 0, state == null)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    /** Android's time limit for this kind of work ran out. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        container.backup.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        watching?.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "backup"
        const val ID = 42
    }
}
