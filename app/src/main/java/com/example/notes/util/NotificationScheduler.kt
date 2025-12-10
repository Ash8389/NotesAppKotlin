package com.example.notes.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.notes.data.model.NotesDataModel
import com.example.notes.widget.ColorOption
import androidx.compose.ui.graphics.toArgb

object NotificationScheduler {

    fun scheduleNotification(context: Context, note: NotesDataModel) {
        if (note.reminder == null) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("title", note.title)
            // Use a short description for the notification
            val shortDesc = if (note.description.length > 50) note.description.take(50) + "..." else note.description
            putExtra("message", shortDesc)
            putExtra("noteId", note.id)
            
            // Get color ARGB
            val colorOption = ColorOption.values().getOrElse(note.colorIndex) { ColorOption.Default }
            // Since we are in non-composable context, we need to map ColorOption myself or assume toArgb works if Compose is on classpath
            putExtra("color", colorOption.lightColor.toArgb()) 
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            note.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (note.reminder > System.currentTimeMillis()) {
                 if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                     if (alarmManager.canScheduleExactAlarms()) {
                         alarmManager.setExactAndAllowWhileIdle(
                             AlarmManager.RTC_WAKEUP,
                             note.reminder,
                             pendingIntent
                         )
                     } else {
                         // Fallback or request permission - for now just use set
                         alarmManager.setAndAllowWhileIdle(
                             AlarmManager.RTC_WAKEUP,
                             note.reminder,
                             pendingIntent
                         )
                     }
                 } else {
                     alarmManager.setExactAndAllowWhileIdle(
                         AlarmManager.RTC_WAKEUP,
                         note.reminder,
                         pendingIntent
                     )
                 }
                Log.d("NotificationScheduler", "Scheduled notification for note ${note.title} at ${note.reminder}")
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    fun cancelNotification(context: Context, note: NotesDataModel) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            note.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}
