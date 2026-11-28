package com.example.elderlysupport.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val promemoriaId = intent.getLongExtra(ReminderScheduler.EXTRA_PROMEMORIA_ID, -1L)
        val nomeFarmaco = intent.getStringExtra(ReminderScheduler.EXTRA_NOME_FARMACO) ?: return
        if (promemoriaId <= 0L) return

        val serviceIntent = Intent(context, ReminderSpeechService::class.java).apply {
            putExtra(ReminderScheduler.EXTRA_PROMEMORIA_ID, promemoriaId)
            putExtra(ReminderScheduler.EXTRA_NOME_FARMACO, nomeFarmaco)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}