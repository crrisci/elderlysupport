package com.example.elderlysupport.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.elderlysupport.MainActivity
import com.example.elderlysupport.data.Promemoria
import java.time.ZonedDateTime

object ReminderScheduler {

    const val EXTRA_PROMEMORIA_ID = "extra_promemoria_id"
    const val EXTRA_NOME_FARMACO = "extra_nome_farmaco"

    // 1 = Lunedì ... 7 = Domenica (standard java.time.DayOfWeek)
    val GIORNI_ETICHETTE: List<Pair<Int, String>> = listOf(
        1 to "Lun",
        2 to "Mar",
        3 to "Mer",
        4 to "Gio",
        5 to "Ven",
        6 to "Sab",
        7 to "Dom"
    )

    fun parseGiorni(giorni: String): Set<Int> {
        return giorni.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
    }

    fun serializzaGiorni(giorni: Set<Int>): String {
        return giorni.filter { it in 1..7 }.sorted().joinToString(",")
    }

    fun formattaGiorni(giorni: String): String {
        val attivi = parseGiorni(giorni)
        if (attivi.size == 7) return "Tutti i giorni"
        if (attivi.isEmpty()) return "Nessun giorno"
        return GIORNI_ETICHETTE
            .filter { it.first in attivi }
            .joinToString(", ") { it.second }
    }

    fun formattaOrario(ora: Int, minuto: Int): String {
        return "%02d:%02d".format(ora, minuto)
    }

    fun calcolaProssimoScatto(
        ora: Int,
        minuto: Int,
        giorni: Set<Int>,
        riferimento: ZonedDateTime = ZonedDateTime.now()
    ): ZonedDateTime? {
        if (giorni.isEmpty()) return null
        val oggi = riferimento.toLocalDate()

        for (offset in 0L..7L) {
            val data = oggi.plusDays(offset)
            if (data.dayOfWeek.value in giorni) {
                val candidato = data.atTime(ora, minuto).atZone(riferimento.zone)
                if (candidato.isAfter(riferimento)) {
                    return candidato
                }
            }
        }
        return null
    }

    fun programma(
        context: Context,
        promemoria: Promemoria,
        nomeFarmaco: String,
        riferimento: ZonedDateTime = ZonedDateTime.now()
    ) {
        val giorniAttivi = parseGiorni(promemoria.giorni)
        val prossimoScatto = calcolaProssimoScatto(
            ora = promemoria.ora,
            minuto = promemoria.minuto,
            giorni = giorniAttivi,
            riferimento = riferimento
        ) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMillis = prossimoScatto.toInstant().toEpochMilli()
        val alarmPendingIntent = creaPendingIntent(context, promemoria.id, nomeFarmaco)

        val puoUsareEsatto = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (puoUsareEsatto) {
            val apriAppIntent = PendingIntent.getActivity(
                context,
                promemoria.id.toInt(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val infoSveglia = AlarmManager.AlarmClockInfo(triggerMillis, apriAppIntent)
            alarmManager.setAlarmClock(infoSveglia, alarmPendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                alarmPendingIntent
            )
        }
    }

    fun annulla(context: Context, promemoriaId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            promemoriaId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun creaPendingIntent(
        context: Context,
        promemoriaId: Long,
        nomeFarmaco: String
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PROMEMORIA_ID, promemoriaId)
            putExtra(EXTRA_NOME_FARMACO, nomeFarmaco)
        }
        return PendingIntent.getBroadcast(
            context,
            promemoriaId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}