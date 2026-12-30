package com.phonetrackpad.app.bluetooth

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.phonetrackpad.app.MainActivity
import com.phonetrackpad.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class HidService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): HidService = this@HidService
    }

    private val binder = LocalBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notifyJob: Job? = null

    lateinit var manager: HidConnectionManager
        private set

    val state: StateFlow<HidUiState>
        get() = manager.state

    override fun onCreate() {
        super.onCreate()
        instance = this
        manager = HidConnectionManager(applicationContext)
        createChannel()
        startAsForeground(getString(R.string.hid_notification_idle))
        manager.start()
        notifyJob = scope.launch {
            manager.state.collectLatest { ui ->
                val text = when (ui.link) {
                    LinkState.CONNECTED -> "Connected to ${ui.hostName ?: "host"}"
                    LinkState.CONNECTING -> "Connecting…"
                    LinkState.READY -> getString(R.string.hid_notification_idle)
                    LinkState.ERROR -> ui.message
                    else -> ui.message
                }
                updateNotification(text)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> manager.disconnect()
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        notifyJob?.cancel()
        manager.stop()
        scope.cancel()
        instance = null
        super.onDestroy()
    }

    fun connect(address: String) = manager.connect(address)
    fun disconnect() = manager.disconnect()
    fun refreshBonded() = manager.refreshBonded()
    fun sendMouse(report: ByteArray) = manager.sendMouse(report)
    fun sendKeyboard(report: ByteArray) = manager.sendKeyboard(report)
    fun sendConsumer(report: ByteArray) = manager.sendConsumer(report)
    fun releaseAllInputs() = manager.releaseAllInputs()
    fun isConnected() = manager.isConnected()

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.hid_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Bluetooth HID session alive"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun startAsForeground(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val disconnect = PendingIntent.getService(
            this,
            1,
            Intent(this, HidService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.hid_notification_title))
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Disconnect", disconnect)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "hid_session"
        const val NOTIFICATION_ID = 42
        const val ACTION_DISCONNECT = "com.phonetrackpad.app.action.DISCONNECT"
        const val ACTION_STOP = "com.phonetrackpad.app.action.STOP"

        @Volatile
        var instance: HidService? = null
            private set

        fun start(context: Context) {
            val intent = Intent(context, HidService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HidService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
