package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "Upcoming Commitment" }
        val body = inputData.getString(KEY_BODY).orEmpty().ifBlank { "Check My Day for details." }
        val channelId = inputData.getString(KEY_CHANNEL).orEmpty().ifBlank { NotificationHelper.CHANNEL_ACADEMIC }
        val quietEnabled = inputData.getBoolean(KEY_QUIET_ENABLED, false)
        val quietStart = inputData.getString(KEY_QUIET_START).orEmpty()
        val quietEnd = inputData.getString(KEY_QUIET_END).orEmpty()

        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (NotificationHelper.isInsideQuietHours(quietEnabled, quietStart, quietEnd, nowMin)) {
            return Result.success()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        NotificationHelper.ensureChannels(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_razaberry)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            val notifId = (inputData.getString(KEY_TASK_ID) ?: title).hashCode()
            NotificationManagerCompat.from(applicationContext).notify(notifId, notification)
        }
        return Result.success()
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_CHANNEL = "channel"
        const val KEY_QUIET_ENABLED = "quiet_enabled"
        const val KEY_QUIET_START = "quiet_start"
        const val KEY_QUIET_END = "quiet_end"

        fun schedule(
            context: Context,
            taskId: String,
            title: String,
            body: String,
            delayMinutes: Long,
            channelId: String = NotificationHelper.CHANNEL_ACADEMIC,
            quietEnabled: Boolean = false,
            quietStart: String = "22:30",
            quietEnd: String = "06:30"
        ) {
            val data = Data.Builder()
                .putString(KEY_TASK_ID, taskId)
                .putString(KEY_TITLE, title.take(100))
                .putString(KEY_BODY, body.take(240))
                .putString(KEY_CHANNEL, channelId)
                .putBoolean(KEY_QUIET_ENABLED, quietEnabled)
                .putString(KEY_QUIET_START, quietStart)
                .putString(KEY_QUIET_END, quietEnd)
                .build()

            val request = OneTimeWorkRequestBuilder<SmartReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "razaberry_rem_$taskId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context, taskId: String) {
            WorkManager.getInstance(context).cancelUniqueWork("razaberry_rem_$taskId")
        }

        /**
         * Calculates exact WorkManager delay minutes so reminders fire leadMinutes before
         * deadlineDate/deadlineTime. Returns null if the deadline is already in the past.
         */
        fun computeLeadDelayMinutes(
            deadlineDate: String,
            deadlineTime: String,
            leadMinutes: Int,
            now: LocalDateTime = LocalDateTime.now()
        ): Long? {
            if (leadMinutes <= 0) return null
            val date = runCatching { LocalDate.parse(deadlineDate.trim()) }.getOrNull() ?: return 15L
            val time = if (deadlineTime.isBlank()) {
                LocalTime.of(9, 0)
            } else {
                val parts = deadlineTime.trim().split(":")
                val h = parts.getOrNull(0)?.toIntOrNull()
                val m = parts.getOrNull(1)?.toIntOrNull()
                if (h != null && m != null && h in 0..23 && m in 0..59) LocalTime.of(h, m) else LocalTime.of(9, 0)
            }
            val triggerAt = LocalDateTime.of(date, time).minusMinutes(leadMinutes.toLong())
            val deltaMin = ChronoUnit.MINUTES.between(now, triggerAt)
            return when {
                deltaMin > 0 -> deltaMin.coerceAtMost(7L * 24 * 60)
                ChronoUnit.MINUTES.between(now, LocalDateTime.of(date, time)) > 0 -> 1L
                else -> null
            }
        }
    }
}
