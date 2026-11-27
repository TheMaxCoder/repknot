package com.repknot.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews

object RestCountdown {
    // Stopping a service that was started with startForegroundService before it calls
    // startForeground crashes the app, so a stop that arrives first is deferred to the service.
    // Both sides run on the main thread.
    internal var pendingStarts = 0
    internal var stopRequested = false
    private const val START = "start"
    private const val END = "end"
    private const val EXERCISE = "exercise"

    fun start(context: Context, startMillis: Long, endMillis: Long, exerciseName: String) {
        if (!context.getSystemService(NotificationManager::class.java).areNotificationsEnabled() ||
            endMillis <= System.currentTimeMillis()) return
        runCatching {
            context.startForegroundService(Intent(context, RestCountdownService::class.java)
                .putExtra(START, startMillis).putExtra(END, endMillis).putExtra(EXERCISE, exerciseName))
            pendingStarts++
            stopRequested = false
        }.onFailure { Log.w("RestCountdown", "Could not start countdown service", it) }
    }

    fun stop(context: Context) {
        if (pendingStarts > 0) stopRequested = true
        else {
            context.stopService(Intent(context, RestCountdownService::class.java))
            clear(context)
        }
    }

    // The system posts notification updates with a short delay (notification assistant), so an
    // update sent just before stopForeground can land after it and stay as an orphan without the
    // foreground-service flag; its countdown then keeps running (owner phone, 2026-11-28). Cancel
    // now and again once any pending update has landed. Each update also expires at the rest end.
    internal fun clear(context: Context) {
        val app = context.applicationContext
        val manager = app.getSystemService(NotificationManager::class.java)
        manager.cancel(ID)
        Handler(Looper.getMainLooper()).postDelayed({ if (pendingStarts == 0 && !running) manager.cancel(ID) }, 1500)
    }

    internal var running = false
    internal const val ID = 47001

    internal fun startMillis(intent: Intent) = intent.getLongExtra(START, 0)
    internal fun endMillis(intent: Intent) = intent.getLongExtra(END, 0)
    internal fun exercise(intent: Intent) = intent.getStringExtra(EXERCISE).orEmpty()
}

class RestCountdownService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var startMillis = 0L
    private var endMillis = 0L
    private var exercise = ""
    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            if (now >= endMillis) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            // Leave the last second to stopForeground rather than racing it with an update.
            if (endMillis - now < 1000) { handler.postDelayed(this, endMillis - now); return }
            getSystemService(NotificationManager::class.java).notify(ID, notification(now))
            handler.postDelayed(this, minOf(1000L, endMillis - now))
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.rest_countdown_channel_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = getString(R.string.rest_countdown_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        RestCountdown.pendingStarts = (RestCountdown.pendingStarts - 1).coerceAtLeast(0)
        startMillis = RestCountdown.startMillis(intent)
        endMillis = RestCountdown.endMillis(intent)
        exercise = RestCountdown.exercise(intent)
        val now = System.currentTimeMillis()
        startForeground(ID, notification(now))
        RestCountdown.running = true
        handler.removeCallbacks(tick)
        if (RestCountdown.stopRequested && RestCountdown.pendingStarts == 0) {
            RestCountdown.stopRequested = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else handler.post(tick)
        return START_NOT_STICKY
    }

    private fun notification(now: Long): Notification {
        val views = RemoteViews(packageName, R.layout.notification_rest_countdown).apply {
            setTextViewText(R.id.rest_countdown_label, getString(R.string.rest_countdown_label, exercise))
            setChronometer(R.id.rest_countdown_clock, SystemClock.elapsedRealtime() + (endMillis - now), null, true)
            setChronometerCountDown(R.id.rest_countdown_clock, true)
            setProgressBar(R.id.rest_countdown_progress, 1000, restCountdownLevel(now, startMillis, endMillis), false)
        }
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setContentIntent(open)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setTimeoutAfter((endMillis - now).coerceAtLeast(1))
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        stopForeground(STOP_FOREGROUND_REMOVE)
        RestCountdown.running = false
        RestCountdown.clear(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "rest_countdown"
        private const val ID = RestCountdown.ID
    }
}
