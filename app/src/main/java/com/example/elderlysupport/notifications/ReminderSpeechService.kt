package com.example.elderlysupport.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.elderlysupport.MainActivity
import com.example.elderlysupport.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

class ReminderSpeechService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var sintesiVocale: SintesiVocale? = null
    private val timeoutRunnable = Runnable { terminaLasciandoNotifica() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val promemoriaId = intent?.getLongExtra(ReminderScheduler.EXTRA_PROMEMORIA_ID, -1L) ?: -1L
        val nomeFallback = intent?.getStringExtra(ReminderScheduler.EXTRA_NOME_FARMACO) ?: "il tuo farmaco"

        creaCanaleNotifica()
        val notificationId = NOTIFICATION_BASE_ID + (promemoriaId.toInt() and 0x7FFF)
        val notificaIniziale = costruisciNotifica(nomeFallback)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                notificationId,
                notificaIniziale,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(notificationId, notificaIniziale)
        }

        mainHandler.removeCallbacks(timeoutRunnable)
        mainHandler.postDelayed(timeoutRunnable, 20_000L)

        scope.launch {
            val db = AppDatabase.getDatabase(applicationContext)
            val promemoria = if (promemoriaId > 0L) db.promemoriaDao().getPerId(promemoriaId) else null
            val farmaco = promemoria?.let { db.farmacoDao().getPerId(it.farmacoId) }

            if (promemoria == null || farmaco == null) {
                withContext(Dispatchers.Main) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return@launch
            }

            ReminderScheduler.programma(
                context = applicationContext,
                promemoria = promemoria,
                nomeFarmaco = farmaco.nome,
                riferimento = ZonedDateTime.now().plusMinutes(1)
            )

            withContext(Dispatchers.Main) {
                avviaLetturaVocale(farmaco.nome)
            }
        }

        return START_NOT_STICKY
    }

    private fun avviaLetturaVocale(nomeFarmaco: String) {
        sintesiVocale?.rilascia()
        sintesiVocale = SintesiVocale(applicationContext)
        sintesiVocale?.leggiPromemoriaFarmaco(nomeFarmaco) {
            terminaLasciandoNotifica()
        }
    }

    private fun terminaLasciandoNotifica() {
        mainHandler.removeCallbacks(timeoutRunnable)
        stopForeground(STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    private fun creaCanaleNotifica() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canale = NotificationChannel(
                CHANNEL_ID,
                "Promemoria vocali farmaci",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avvisi con lettura vocale agli orari impostati"
                setSound(null, null) // Silenzia il beep di sistema così la voce si sente pulita
                enableVibration(true)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(canale)
        }
    }

    private fun costruisciNotifica(nomeFarmaco: String): Notification {
        val apriApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Promemoria farmaco")
            .setContentText("È ora di prendere $nomeFarmaco")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(apriApp)
            .build()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(timeoutRunnable)
        sintesiVocale?.rilascia()
        sintesiVocale = null
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL_ID = "medicine_reminders_voice_v2"
        const val NOTIFICATION_BASE_ID = 2000
    }
}