package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object NotificationHelper {
    private const val CHANNEL_ID = "guidelight_daily_digest"
    private const val TAG = "GuidelightNotif"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notif_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showAlertNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.d(TAG, "POST_NOTIFICATIONS not granted; skipped local banner.")
            return
        }
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting notification: ${e.message}")
        }
    }

    fun shareSummary(context: Context, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(intent, "Send Progress Update").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun emailRecipients(context: Context, emails: List<String>, subject: String, body: String) {
        val validEmails = emails.filter { it.isNotBlank() }
        if (validEmails.isEmpty()) {
            shareSummary(context, subject, body)
            return
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, validEmails.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            shareSummary(context, subject, body)
        }
    }

    fun buildPlainDigestText(
        studentName: String,
        gradeLevel: String,
        subjects: List<SubjectTrack>,
        todayLessons: List<DailyLesson>,
        focusAreas: List<SubjectTrack>,
        aiHighlight: String? = null,
    ): String {
        val completedCount = todayLessons.count { it.completed }
        val totalMinutes = todayLessons.sumOf { it.minutesSpent }
        val avgScore = if (subjects.isNotEmpty()) {
            subjects.map { it.scorePercent }.average().toInt()
        } else {
            0
        }
        return buildString {
            appendLine("Guidelight Daily Update — $studentName ($gradeLevel)")
            appendLine("Date: ${todayDateKey()}")
            appendLine()
            appendLine("Daily Snapshot:")
            appendLine("• Overall Average: $avgScore%")
            appendLine("• Lessons Completed Today: $completedCount / ${todayLessons.size}")
            appendLine("• Study Time: $totalMinutes min")
            if (focusAreas.isNotEmpty()) {
                appendLine()
                appendLine("Focus & Growth Areas:")
                focusAreas.forEach { area ->
                    val noteSuffix = if (area.teacherNote.isNotBlank()) " — ${area.teacherNote}" else ""
                    appendLine("• [${area.pillarEnum.label}] ${area.title}: ${area.scorePercent}% (${area.sourceApp})$noteSuffix")
                }
            }
            if (!aiHighlight.isNullOrBlank()) {
                appendLine()
                appendLine("Suggested Support Plan:")
                appendLine(aiHighlight)
            }
            appendLine()
            append("Shared via Guidelight Family & Teacher Hub")
        }
    }
}
