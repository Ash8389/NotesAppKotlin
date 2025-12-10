package com.example.notes.util

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.notes.MainActivity
import com.example.notes.R

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Note Reminder"
        val message = intent.getStringExtra("message") ?: "You have a reminder!"
        val noteId = intent.getStringExtra("noteId")
        val colorArgb = intent.getIntExtra("color", 0)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create Intent to launch app when notification is clicked
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // You could pass noteId here to open specific note
            if (noteId != null) {
                putExtra("noteId", noteId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            noteId.hashCode(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, "reminder_channel")
            .setSmallIcon(R.mipmap.ic_launcher_round) // Replace with a vector icon if available, usually ic_notification
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setColor(colorArgb)
            .setColorized(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))

        // Use noteId hashcode as notification ID to allow multiple distinct notifications
        notificationManager.notify(noteId.hashCode(), builder.build())
    }
}
