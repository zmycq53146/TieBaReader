package com.tiebareader.app.feature.sign

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tiebareader.app.MainActivity
import com.tiebareader.app.R

class SignNotificationManager(private val context: Context) {

    private val systemManager = context.getSystemService(NotificationManager::class.java)
    private val compatManager = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            "后台签到进度",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "显示正在进行的贴吧后台签到进度"
            setShowBadge(false)
        }

        val resultChannel = NotificationChannel(
            CHANNEL_RESULT,
            "后台签到结果",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "后台签到完成或异常停止时通知结果"
        }

        systemManager?.createNotificationChannel(progressChannel)
        systemManager?.createNotificationChannel(resultChannel)
    }

    fun buildProgressNotification(state: SignRunUiState): Notification {
        ensureChannels()
        val title = when (state.phase) {
            SignPhase.LOADING -> "正在准备后台签到…"
            SignPhase.PAUSED -> "签到已暂停 (${state.doneCount}/${state.total})"
            SignPhase.SIGNING -> when {
                state.nextDelaySeconds > 0 -> "后台签到中 (${state.doneCount}/${state.total}) · ${state.nextDelaySeconds}秒后继续"
                state.currentName != null -> "正在签到 · ${state.currentName} (${state.doneCount}/${state.total})"
                else -> "后台签到中 (${state.doneCount}/${state.total})"
            }
            SignPhase.DONE -> "签到已结束 (${state.doneCount}/${state.total})"
        }

        val content = buildString {
            append("成功 ${state.successCount} · 已签 ${state.alreadyCount} · 失败 ${state.failedCount}")
            state.accountName?.takeIf { it.isNotBlank() }?.let {
                append(" · $it")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification_sign)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openSignRunIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (state.phase == SignPhase.LOADING || state.total <= 0) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(state.total, state.doneCount, false)
        }

        if (state.phase == SignPhase.PAUSED) {
            builder.addAction(0, "继续", serviceActionIntent(SignForegroundService.ACTION_RESUME, 101))
            builder.addAction(0, "停止", serviceActionIntent(SignForegroundService.ACTION_STOP, 102))
        } else if (state.phase == SignPhase.SIGNING || state.phase == SignPhase.LOADING) {
            builder.addAction(0, "暂停", serviceActionIntent(SignForegroundService.ACTION_PAUSE, 103))
            builder.addAction(0, "停止", serviceActionIntent(SignForegroundService.ACTION_STOP, 102))
        }

        return builder.build()
    }

    fun updateProgress(state: SignRunUiState) {
        if (!canPostNotifications()) return
        runCatching {
            compatManager.notify(PROGRESS_NOTIFICATION_ID, buildProgressNotification(state))
        }
    }

    fun postResult(state: SignRunUiState) {
        if (!canPostNotifications()) return
        ensureChannels()

        val succeeded = state.successCount + state.alreadyCount
        val title = when {
            state.error != null -> "后台签到失败"
            state.stoppedByUser -> "后台签到已停止"
            state.failedCount > 0 -> "后台签到完成：成功 $succeeded 个，失败 ${state.failedCount} 个"
            state.total > 0 -> "后台签到完成 ($succeeded/${state.total})"
            else -> "后台签到完成"
        }
        val text = state.error
            ?: state.message
            ?: "点击查看本次签到详情"

        val notification = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_notification_sign)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openSignRunIntent())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        runCatching {
            compatManager.notify(RESULT_NOTIFICATION_ID, notification)
        }
    }

    fun cancelResult() {
        compatManager.cancel(RESULT_NOTIFICATION_ID)
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return compatManager.areNotificationsEnabled()
    }

    private fun openSignRunIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_SIGN_RUN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SIGN_RUN, true)
        }
        return PendingIntent.getActivity(
            context,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, SignForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getForegroundService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_PROGRESS = "sign_progress"
        const val CHANNEL_RESULT = "sign_result"
        const val PROGRESS_NOTIFICATION_ID = 4001
        const val RESULT_NOTIFICATION_ID = 4002
        const val ACTION_OPEN_SIGN_RUN = "com.tiebareader.app.action.OPEN_SIGN_RUN"
        const val EXTRA_OPEN_SIGN_RUN = "extra_open_sign_run"
    }
}
