package com.example.elderlysupport

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import com.example.elderlysupport.ui.PressButton
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.elderlysupport.medicine.MedicineExpiry
import com.example.elderlysupport.medicine.ExpiryStatus
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import androidx.compose.ui.unit.dp
import com.example.elderlysupport.data.AppDatabase
import com.example.elderlysupport.data.Farmaco
import com.example.elderlysupport.medicine.MedicineScannerScreen
import com.example.elderlysupport.notifications.ReminderSettingsActivity
import com.example.elderlysupport.ui.MedicineArtwork
import com.example.elderlysupport.ui.theme.Mint
import com.example.elderlysupport.ui.theme.Pine
import kotlinx.coroutines.launch

@Composable
fun SchermataProva() {
    val context = LocalContext.current
    val dao = remember { AppDatabase.getDatabase(context).farmacoDao() }
    val scope = rememberCoroutineScope()
    val medicines by remember { dao.getTutti() }.collectAsState(initial = emptyList())
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    val today = LocalDate.now()
    val sortedMedicines = remember(medicines, today) {
        medicines.sortedBy { MedicineExpiry.fromStorage(it.scadenza)?.status(today)?.ordinal ?: Int.MAX_VALUE }
    }
    var scanner by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Farmaco?>(null) }

    BackHandler(enabled = scanner) { scanner = false }
    AnimatedContent(
        targetState = scanner,
        transitionSpec = {
            val direction = if (targetState) 1 else -1
            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { direction * it / 10 })
                .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -direction * it / 12 })
        },
        label = "Navigazione scanner"
    ) { showScanner ->
        if (showScanner) {
            MedicineScannerScreen(onMedicineConfirmed = {
                scope.launch {
                    dao.inserisci(Farmaco(nome = it.name, scadenza = it.expiry.storageValue()))
                    scanner = false
                }
            })
            return@AnimatedContent
        }
        val palette = MaterialTheme.colorScheme
        val type = MaterialTheme.typography
        Scaffold(containerColor = palette.background) { inset ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inset),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item { Text("I miei farmaci", Modifier.padding(top = 8.dp), style = type.headlineLarge) }
                item {
                    if (medicines.isNotEmpty()) {
                        Surface(onClick = { scanner = true }, shape = RoundedCornerShape(16.dp), color = Pine, contentColor = Mint) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MedicineArtwork(Modifier.size(46.dp))
                                Text("Apri scanner", Modifier.weight(1f), style = type.titleMedium)
                                Text("›", style = type.headlineMedium)
                            }
                        }
                    } else Surface(shape = RoundedCornerShape(24.dp), color = Pine, contentColor = Mint) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Scansiona la confezione", Modifier.weight(1f), style = type.headlineMedium)
                                MedicineArtwork(Modifier.size(98.dp))
                            }
                            PressButton(onClick = { scanner = true }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Pine)) {
                                Text("Apri scanner")
                            }
                        }
                    }
                }
                item {
                    OutlinedCard(
                        onClick = { context.startActivity(Intent(context, ReminderSettingsActivity::class.java)) },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = palette.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Promemoria farmaci", style = type.titleMedium)
                                Text("Prova una notifica", color = palette.onSurfaceVariant, style = type.bodyMedium)
                            }
                            Text("›", style = type.headlineMedium)
                        }
                    }
                }
                item {
                    Text("Farmaci salvati", Modifier.padding(top = 8.dp), style = type.headlineMedium)
                    TextButton(onClick = { manual = true }) { Text("+  Inserisci a mano") }
                }
                if (medicines.isEmpty()) item {
                    Text("Nessun farmaco salvato. Scansiona una confezione o inserisci il nome a mano.", color = palette.onSurfaceVariant)
                }
                items(sortedMedicines, key = { it.id }) { medicine ->
                    Surface(onClick = { detailId = medicine.id }, shape = RoundedCornerShape(16.dp),
                        color = palette.surface, border = BorderStroke(1.dp, palette.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(medicine.nome, style = type.titleMedium)
                            Text(medicine.scadenza?.let { "Scadenza · ${formatExpiry(it)}" } ?: "Scadenza non indicata",
                                color = palette.onSurfaceVariant)
                            ExpiryBadge(MedicineExpiry.fromStorage(medicine.scadenza)?.status(today))
                            if (medicine.esempio) Text("Dati di esempio", style = type.labelMedium, color = palette.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (manual) ManualMedicineDialog(onClose = { manual = false }, onSave = { name, expiry ->
        manual = false
        scope.launch { dao.inserisci(Farmaco(nome = name, scadenza = expiry)) }
    })
    medicines.firstOrNull { it.id == detailId }?.let { medicine ->
        AlertDialog(onDismissRequest = { detailId = null }, title = { Text(medicine.nome) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(medicine.scadenza?.let { "Scadenza · ${formatExpiry(it)}" } ?: "Scadenza non indicata")
                ExpiryBadge(MedicineExpiry.fromStorage(medicine.scadenza)?.status(today))
                if (medicine.esempio) Text("Dati di esempio")
            } },
            confirmButton = { TextButton(onClick = { detailId = null }) { Text("Chiudi") } },
            dismissButton = { TextButton(onClick = { detailId = null; toDelete = medicine }) { Text("Elimina") } })
    }
    toDelete?.let { medicine ->
        AlertDialog(onDismissRequest = { toDelete = null }, title = { Text("Eliminare il farmaco?") },
            text = { Text(medicine.nome) }, dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annulla") } },
            confirmButton = { TextButton(onClick = { toDelete = null; scope.launch { dao.elimina(medicine) } }) { Text("Elimina") } })
    }
}

@Composable
private fun ManualMedicineDialog(onClose: () -> Unit, onSave: (String, String?) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Aggiungi farmaco") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Nome del farmaco") }, singleLine = true)
            OutlinedTextField(expiry, { expiry = it }, label = { Text("Scadenza (facoltativa)") }, placeholder = { Text("2027-03") }, singleLine = true)
        }
    }, confirmButton = {
        PressButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), expiry.trim().ifEmpty { null }) }) { Text("Salva farmaco") }
    }, dismissButton = { TextButton(onClick = onClose) { Text("Annulla") } })
}

private val dayDisplay = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ITALIAN)
private val monthDisplay = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ITALIAN)

private fun formatExpiry(value: String): String = try {
    if (value.length == 7) YearMonth.parse(value).format(monthDisplay)
    else LocalDate.parse(value).format(dayDisplay)
} catch (_: DateTimeParseException) {
    value
}


@Composable
private fun ExpiryBadge(status: ExpiryStatus?) {
    val palette = MaterialTheme.colorScheme
    val expired = status == ExpiryStatus.EXPIRED
    if (!expired && status != ExpiryStatus.EXPIRING_SOON) return
    val dark = isSystemInDarkTheme()
    Surface(shape = RoundedCornerShape(8.dp),
        color = if (expired) palette.errorContainer else if (dark) Color(0xFF503C18) else Color(0xFFFFEBC4),
        contentColor = if (expired) palette.onErrorContainer else if (dark) Color(0xFFFFDF99) else Color(0xFF664500)) {
        Text(if (expired) "Scaduto" else "In scadenza", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}
