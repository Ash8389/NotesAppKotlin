package com.example.notes.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.notes.repository.NoteRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var noteRepository: NoteRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            CoroutineScope(Dispatchers.IO).launch {
                val currentTime = System.currentTimeMillis()
                val futureNotes = noteRepository.getFutureReminders(currentTime)
                
                futureNotes.forEach { note ->
                    NotificationScheduler.scheduleNotification(context, note)
                }
            }
        }
    }
}
