package com.example.elderlysupport.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.elderlysupport.R
import com.example.elderlysupport.data.AppDatabase
import com.example.elderlysupport.data.Farmaco
import com.example.elderlysupport.data.Promemoria
import com.example.elderlysupport.notifications.MedicineNotifications.Availability
import com.example.elderlysupport.notifications.MedicineNotifications.SendResult
import com.example.elderlysupport.ui.theme.ElderlySupportTheme
import kotlinx.coroutines.launch
import android.media.AudioManager

class ReminderSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_ALARM
        enableEdgeToEdge()
        setContent { ElderlySupportTheme { ReminderSettings() } }
    }

    @Composable
    private fun ReminderSettings() {
        val db = remember { AppDatabase.getDatabase(applicationContext) }
        val farmaci by remember { db.farmacoDao().getTutti() }.collectAsState(initial = emptyList())
        val promemoriaList by remember { db.promemoriaDao().osservaTutti() }.collectAsState(initial = emptyList())
        val scope = rememberCoroutineScope()

        val notifications = remember { MedicineNotifications(applicationContext) }
        var availability by remember { mutableStateOf(notifications.availability()) }
        var resultMessage by rememberSaveable { mutableStateOf(R.string.result_initial) }

        var statoVoce by remember { mutableStateOf("Inizializzazione sintesi vocale...") }
        val sintesiVocale = remember {
            SintesiVocale(applicationContext) { pronto, errore ->
                statoVoce = if (pronto) {
                    "Voce italiana pronta (funziona anche offline)."
                } else {
                    errore ?: "Sintesi vocale non disponibile."
                }
            }
        }

        var mostraDialogNuovo by rememberSaveable { mutableStateOf(false) }
        var promemoriaInModifica by remember { mutableStateOf<Promemoria?>(null) }

        DisposableEffect(lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) availability = notifications.availability()
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                sintesiVocale.rilascia()
            }
        }

        fun sendDemo() {
            val onTap = PendingIntent.getActivity(
                this@ReminderSettingsActivity, 0,
                Intent(this@ReminderSettingsActivity, ReminderSettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val esito = notifications.showReminder(
                DEMO_NOTIFICATION_ID, getString(R.string.demo_title), getString(R.string.demo_message), onTap,
            )
            resultMessage = when (esito) {
                SendResult.SENT -> {
                    val nomeEsempio = farmaci.firstOrNull()?.nome ?: "Tachipirina"
                    sintesiVocale.leggiPromemoriaFarmaco(nomeEsempio)
                    R.string.result_sent
                }
                SendResult.PERMISSION_REQUIRED -> R.string.result_denied
                SendResult.APP_DISABLED -> R.string.status_app_disabled
                SendResult.CHANNEL_DISABLED -> R.string.status_channel_disabled
            }
            availability = notifications.availability()
        }

        val permissionRequest = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) sendDemo() else {
                resultMessage = R.string.result_denied
                availability = notifications.availability()
            }
        }

        val farmaciPerId = remember(farmaci) { farmaci.associateBy { it.id } }

        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.demo_heading), style = MaterialTheme.typography.headlineMedium)

                // Sezione promemoria reali + voce
                Text("Orari e promemoria vocali", style = MaterialTheme.typography.titleLarge)
                Text(statoVoce, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        enabled = farmaci.isNotEmpty(),
                        onClick = { mostraDialogNuovo = true }
                    ) {
                        Text("+ Aggiungi orario")
                    }
                    OutlinedButton(onClick = {
                        val nomeEsempio = farmaci.firstOrNull()?.nome ?: "Tachipirina"
                        sintesiVocale.leggiPromemoriaFarmaco(nomeEsempio)
                    }) {
                        Text("Prova voce")
                    }
                }

                if (farmaci.isEmpty()) {
                    Text(
                        "Salva prima almeno un farmaco nella schermata principale per impostare un promemoria.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (promemoriaList.isEmpty()) {
                    Text(
                        "Nessun promemoria programmato.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    promemoriaList.forEach { promemoria ->
                        val nomeFarmaco = farmaciPerId[promemoria.farmacoId]?.nome ?: "Farmaco"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(nomeFarmaco, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${ReminderScheduler.formattaOrario(promemoria.ora, promemoria.minuto)} · ${ReminderScheduler.formattaGiorni(promemoria.giorni)}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        sintesiVocale.leggiPromemoriaFarmaco(nomeFarmaco)
                                    }) {
                                        Text("Ascolta")
                                    }
                                    TextButton(onClick = { promemoriaInModifica = promemoria }) {
                                        Text("Modifica")
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            ReminderScheduler.annulla(applicationContext, promemoria.id)
                                            db.promemoriaDao().elimina(promemoria)
                                        }
                                    }) {
                                        Text("Elimina")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                // Sezione prova notifica immediata (esistente)
                Text("Verifica notifiche", style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.demo_description))
                Text(stringResource(when (availability) {
                    Availability.AVAILABLE -> R.string.status_ready
                    Availability.PERMISSION_REQUIRED -> R.string.status_permission
                    Availability.APP_DISABLED -> R.string.status_app_disabled
                    Availability.CHANNEL_DISABLED -> R.string.status_channel_disabled
                }))
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        notifications.availability() == Availability.PERMISSION_REQUIRED
                    ) permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else sendDemo()
                }) { Text(stringResource(R.string.send_notification)) }
                OutlinedButton(onClick = {
                    notifications.cancel(DEMO_NOTIFICATION_ID)
                    resultMessage = R.string.result_cancelled
                }) { Text(stringResource(R.string.cancel_notification)) }
                TextButton(onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse("package:$packageName"))
                    }
                    startActivity(intent)
                }) { Text(stringResource(R.string.notification_settings)) }
                Text(
                    stringResource(resultMessage),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }

        val dialogTarget = promemoriaInModifica
        if (mostraDialogNuovo || dialogTarget != null) {
            PromemoriaDialog(
                farmaci = farmaci,
                promemoriaEsistente = dialogTarget,
                onChiudi = {
                    mostraDialogNuovo = false
                    promemoriaInModifica = null
                },
                onSalva = { farmacoId, ora, minuto, giorni ->
                    mostraDialogNuovo = false
                    promemoriaInModifica = null

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        notifications.availability() == Availability.PERMISSION_REQUIRED
                    ) {
                        permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }

                    val nomeFarmaco = farmaciPerId[farmacoId]?.nome ?: "Farmaco"
                    val giorniSerializzati = ReminderScheduler.serializzaGiorni(giorni)

                    scope.launch {
                        if (dialogTarget == null) {
                            val nuovo = Promemoria(
                                farmacoId = farmacoId,
                                ora = ora,
                                minuto = minuto,
                                giorni = giorniSerializzati
                            )
                            val nuovoId = db.promemoriaDao().inserisci(nuovo)
                            ReminderScheduler.programma(
                                context = applicationContext,
                                promemoria = nuovo.copy(id = nuovoId),
                                nomeFarmaco = nomeFarmaco
                            )
                        } else {
                            val aggiornato = dialogTarget.copy(
                                farmacoId = farmacoId,
                                ora = ora,
                                minuto = minuto,
                                giorni = giorniSerializzati
                            )
                            db.promemoriaDao().aggiorna(aggiornato)
                            ReminderScheduler.programma(
                                context = applicationContext,
                                promemoria = aggiornato,
                                nomeFarmaco = nomeFarmaco
                            )
                        }
                    }
                }
            )
        }
    }

    private companion object {
        const val DEMO_NOTIFICATION_ID = 1001
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromemoriaDialog(
    farmaci: List<Farmaco>,
    promemoriaEsistente: Promemoria?,
    onChiudi: () -> Unit,
    onSalva: (farmacoId: Long, ora: Int, minuto: Int, giorni: Set<Int>) -> Unit
) {
    var farmacoSelezionatoId by remember {
        mutableStateOf(promemoriaEsistente?.farmacoId ?: farmaci.first().id)
    }
    var oraTesto by remember {
        mutableStateOf((promemoriaEsistente?.ora ?: 8).toString().padStart(2, '0'))
    }
    var minutoTesto by remember {
        mutableStateOf((promemoriaEsistente?.minuto ?: 0).toString().padStart(2, '0'))
    }
    var giorniSelezionati by remember {
        mutableStateOf(
            if (promemoriaEsistente != null) {
                ReminderScheduler.parseGiorni(promemoriaEsistente.giorni)
            } else {
                setOf(1, 2, 3, 4, 5, 6, 7)
            }
        )
    }

    val oraValida = oraTesto.toIntOrNull()?.takeIf { it in 0..23 }
    val minutoValido = minutoTesto.toIntOrNull()?.takeIf { it in 0..59 }
    val formValido = oraValida != null && minutoValido != null && giorniSelezionati.isNotEmpty()

    AlertDialog(
        onDismissRequest = onChiudi,
        title = {
            Text(if (promemoriaEsistente == null) "Nuovo promemoria" else "Modifica promemoria")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Farmaco", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    farmaci.forEach { farmaco ->
                        FilterChip(
                            selected = farmaco.id == farmacoSelezionatoId,
                            onClick = { farmacoSelezionatoId = farmaco.id },
                            label = { Text(farmaco.nome) }
                        )
                    }
                }

                Text("Orario (24 ore)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = oraTesto,
                        onValueChange = { input ->
                            if (input.length <= 2 && input.all { it.isDigit() }) oraTesto = input
                        },
                        label = { Text("Ora (0-23)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutoTesto,
                        onValueChange = { input ->
                            if (input.length <= 2 && input.all { it.isDigit() }) minutoTesto = input
                        },
                        label = { Text("Minuti (0-59)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Giorni", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReminderScheduler.GIORNI_ETICHETTE.forEach { (numero, etichetta) ->
                        val attivo = numero in giorniSelezionati
                        FilterChip(
                            selected = attivo,
                            onClick = {
                                giorniSelezionati = if (attivo) {
                                    giorniSelezionati - numero
                                } else {
                                    giorniSelezionati + numero
                                }
                            },
                            label = { Text(etichetta) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = formValido,
                onClick = {
                    if (oraValida != null && minutoValido != null) {
                        onSalva(farmacoSelezionatoId, oraValida, minutoValido, giorniSelezionati)
                    }
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onChiudi) {
                Text("Annulla")
            }
        }
    )
}