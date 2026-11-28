package com.example.elderlysupport.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.elderlysupport.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context.applicationContext)
                val promemoriaList = db.promemoriaDao().getTutti()
                val farmacoDao = db.farmacoDao()

                for (promemoria in promemoriaList) {
                    val farmaco = farmacoDao.getPerId(promemoria.farmacoId)
                    if (farmaco != null) {
                        ReminderScheduler.programma(
                            context = context.applicationContext,
                            promemoria = promemoria,
                            nomeFarmaco = farmaco.nome
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}