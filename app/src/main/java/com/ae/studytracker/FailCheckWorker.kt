package com.ae.studytracker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.LocalDate

class FailCheckWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val startDate = StudyRepository.getStartDate(context)
        val weeks = StudyRepository.loadWeeks(context)
        val today = LocalDate.now()

        val failedWeeks = weeks.filter { StudyRepository.isWeekFailed(it, startDate, today) }

        if (failedWeeks.isNotEmpty()) {
            val firstFailed = failedWeeks.first()
            val title = "Target Missed: ${failedWeeks.size} Week(s) Overdue!"
            val body = "Week ${firstFailed.week} (${firstFailed.subject}) is incomplete. Move to 4th-week backlog or finish today!"
            sendNotification(context, title, body, 1001)
        } else {
            // Check if current active week is due tomorrow or today and still incomplete
            val dueSoon = weeks.firstOrNull { w ->
                val due = StudyRepository.getDueDate(startDate, w.week)
                !w.isCompleted && (due == today || due == today.plusDays(1))
            }
            if (dueSoon != null) {
                val title = "Deadline Alert: Week ${dueSoon.week} (${dueSoon.subject})"
                val body = "Due ${StudyRepository.getDueDate(startDate, dueSoon.week)}. Complete your PYQs & Weekend Target!"
                sendNotification(context, title, body, 1002)
            }
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "ae_fail_alerts"

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "AE Study Fail & Deadline Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifies you immediately when a weekly State AE study target is missed or overdue."
                    enableVibration(true)
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }

        fun sendNotification(context: Context, title: String, message: String, notificationId: Int) {
            createNotificationChannel(context)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
