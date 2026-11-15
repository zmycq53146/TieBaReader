package com.tiebareader.app.feature.sign

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.tiebareader.app.TiebaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SignForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notifications: SignNotificationManager
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var foregroundStarted = false
    private var lastNotifyKey: NotifyThrottleKey? = null

    private val controller: SignTaskController
        get() = (application as TiebaApplication).container.signTaskController

    override fun onCreate() {
        super.onCreate()
        notifications = SignNotificationManager(this)
        notifications.ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val currentState = controller.state.value
        if (!foregroundStarted) {
            ensureForeground(currentState)
        }

        when (intent?.action) {
            ACTION_PAUSE -> {
                controller.pause()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                controller.resume()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                controller.stop()
                stopSelfAndClear()
                return START_NOT_STICKY
            }
        }

        if (!currentState.isRunning) {
            if (!currentState.stoppedByUser && currentState.hasUnreadResult && !controller.isScreenVisible()) {
                notifications.postResult(currentState)
            }
            stopSelfAndClear()
            return START_NOT_STICKY
        }

        notifications.cancelResult()
        observeController()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        controller.stop(reason = "后台运行时间过长，已自动停止", stoppedByUser = false)
        stopSelfAndClear()
        super.onTimeout(startId, fgsType)
    }

    override fun onDestroy() {
        observerJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeController() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            controller.state.collect { state ->
                if (state.isRunning) {
                    updateWakeLock(shouldHold = state.phase == SignPhase.SIGNING || state.phase == SignPhase.LOADING)
                    val key = NotifyThrottleKey(
                        phase = state.phase,
                        doneCount = state.doneCount,
                        total = state.total,
                        currentId = state.currentId,
                        nextDelaySeconds = state.nextDelaySeconds,
                        successCount = state.successCount,
                        alreadyCount = state.alreadyCount,
                        failedCount = state.failedCount,
                    )
                    if (!foregroundStarted) {
                        ensureForeground(state)
                        lastNotifyKey = key
                    } else if (key != lastNotifyKey) {
                        lastNotifyKey = key
                        notifications.updateProgress(state)
                    }
                } else {
                    releaseWakeLock()
                    val shouldNotifyResult = !state.stoppedByUser && !controller.isScreenVisible() &&
                        (state.total > 0 || state.error != null || state.message != null)
                    if (shouldNotifyResult) {
                        notifications.postResult(state)
                    }
                    stopSelfAndClear()
                }
            }
        }
    }

    private fun ensureForeground(state: SignRunUiState) {
        val notification = notifications.buildProgressNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SignNotificationManager.PROGRESS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(SignNotificationManager.PROGRESS_NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun updateWakeLock(shouldHold: Boolean) {
        if (shouldHold) {
            if (wakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                runCatching { wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS) }
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
    }

    private fun stopSelfAndClear() {
        releaseWakeLock()
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
        stopSelf()
    }

    private data class NotifyThrottleKey(
        val phase: SignPhase,
        val doneCount: Int,
        val total: Int,
        val currentId: Long?,
        val nextDelaySeconds: Int,
        val successCount: Int,
        val alreadyCount: Int,
        val failedCount: Int,
    )

    companion object {
        const val ACTION_START = "com.tiebareader.app.sign.START"
        const val ACTION_PAUSE = "com.tiebareader.app.sign.PAUSE"
        const val ACTION_RESUME = "com.tiebareader.app.sign.RESUME"
        const val ACTION_STOP = "com.tiebareader.app.sign.STOP"

        private const val WAKE_LOCK_TAG = "tiebareader:SignForegroundService"
        private const val WAKE_LOCK_TIMEOUT_MS = 15 * 60 * 1000L

        fun start(context: Context) {
            val intent = Intent(context, SignForegroundService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
