package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Native Android Notification Channel setup (Module 13).
 * Creates per-category channels, checks quiet hours, and uses discreet copy for HER.
 */
object NotificationHelper {
    const val CHANNEL_ROUTINE = "razaberry_routine"
    const val CHANNEL_FOCUS = "razaberry_focus"
    const val CHANNEL_ACADEMIC = "razaberry_academic"
    const val CHANNEL_CONNECT = "razaberry_connect"
    const val CHANNEL_DISCREET_WELLNESS = "razaberry_wellness_discreet"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_ROUTINE, "Daily Routine Reminders", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_FOCUS, "Focus Studio Timers", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_ACADEMIC, "Exam & SM-2 Reviews", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_CONNECT, "Connect Friend Updates", NotificationManager.IMPORTANCE_LOW),
            // Intentionally neutral name for discreet privacy on lock screens
            NotificationChannel(CHANNEL_DISCREET_WELLNESS, "Personal Wellness Check-In", NotificationManager.IMPORTANCE_LOW)
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun isInsideQuietHours(
        enabled: Boolean,
        quietStartHhMm: String,
        quietEndHhMm: String,
        currentMinutesOfDay: Int
    ): Boolean {
        if (!enabled) return false
        val start = parseHhMm(quietStartHhMm) ?: return false
        val end = parseHhMm(quietEndHhMm) ?: return false
        return if (start <= end) {
            currentMinutesOfDay in start..end
        } else {
            currentMinutesOfDay >= start || currentMinutesOfDay <= end
        }
    }

    fun discreetWellnessCopy(): String = "Gentle check-in reminder available in your private space."

    private fun parseHhMm(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
