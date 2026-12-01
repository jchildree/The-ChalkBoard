package org.greensidegaming.chalkboard.data.health

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.MainActivity
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class WalkState(
    val active: Boolean = false,
    val hasFix: Boolean = false,
    val miles: Double = 0.0,
    val message: String? = null,
)

private const val CHANNEL = "walk_tracking"
private const val NOTIFICATION_ID = 4201
private const val ACTION_STOP = "org.greensidegaming.chalkboard.STOP_WALK"

// Shorter than this reads as 0.0 mi, so it is not worth a log entry.
private const val MIN_SAVED_MILES = 0.01

/**
 * A foreground service, so GPS keeps running with the screen off or the app closed.
 * ponytail: distance is held in memory, so a killed process loses the walk in
 * progress; write it to disk on each fix if that happens in practice.
 */
class WalkService : Service() {

    private var tracker: WalkGpsTracker? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finishWalk()
        } else if (tracker == null) {
            begin()
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Walk tracking", NotificationManager.IMPORTANCE_LOW),
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification("Waiting for GPS..."), type)
        _state.value = WalkState(active = true)
        tracker = WalkGpsTracker(LocationServices.getFusedLocationProviderClient(this)) { meters ->
            val miles = metersToMiles(meters)
            _state.value = WalkState(active = true, hasFix = true, miles = miles)
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification(String.format(Locale.US, "%.2f mi", miles)))
        }.also { it.start() }
    }

    private fun finishWalk() {
        val miles = tracker?.stop()
        tracker = null
        if (miles != null) {
            if (miles >= MIN_SAVED_MILES) {
                _state.value = WalkState(message = String.format(Locale.US, "Saved a %.2f mi walk.", miles))
                val app = application as ChalkboardApp
                // Written to the phone first; syncing happens later if a server is reachable.
                CoroutineScope(Dispatchers.IO).launch {
                    app.syncRepository.logWalk(LocalDate.now().toString(), miles)
                }
            } else {
                _state.value = WalkState(message = "No distance was recorded, so nothing was saved.")
            }
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tracker?.stop()
        if (tracker != null) _state.value = WalkState()
        tracker = null
        super.onDestroy()
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, WalkService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Tracking your walk")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Stop walk", stop)
            .build()
    }

    companion object {
        private val _state = MutableStateFlow(WalkState())
        val state: StateFlow<WalkState> = _state.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WalkService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, WalkService::class.java).setAction(ACTION_STOP))
        }

        fun report(message: String) {
            _state.value = WalkState(message = message)
        }
    }
}
