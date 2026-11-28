package com.example.elderlysupport.medicine

import com.example.elderlysupport.ui.PressButton
import android.graphics.Rect
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File


private fun createPhotoUri(context: Context): Uri {
    val directory = File(context.cacheDir, "medicine_photos").apply { mkdirs() }
    val photo = File.createTempFile("medicine_", ".jpg", directory)
    return FileProvider.getUriForFile(
        context, "${context.packageName}.medicine.fileprovider", photo
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineScannerScreen(
    onMedicineConfirmed: (RecognizedMedicine) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var reviewUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var labelBounds by rememberSaveable { mutableStateOf<Rect?>(null) }
    var showText by rememberSaveable { mutableStateOf(false) }
    var pendingPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var recognizedText by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var expiryInput by rememberSaveable { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }

    fun process(uri: Uri) {
        reviewUri = null
        showText = false
        recognizedText = ""
        name = ""
        expiryInput = ""
        loading = true
        error = null
        attempted = false
        MedicineOcr.recognize(context, uri) { result ->
            loading = false
            result.fold(
                onSuccess = { review ->
                    val proposal = review.proposal
                    reviewUri = uri
                    labelBounds = review.labelBounds
                    recognizedText = proposal.originalOcrText
                    name = proposal.proposedName.orEmpty()
                    expiryInput = proposal.proposedExpiry?.displayValue().orEmpty()
                    if (proposal.originalOcrText.isBlank()) {
                        error = "Nessun testo leggibile: riprova con una foto nitida."
                    }
                },
                onFailure = { failure ->
                    error = "Impossibile leggere la foto: ${failure.localizedMessage ?: "errore sconosciuto"}"
                }
            )
        }
    }

    val choosePhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) process(uri)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) pendingPhotoUri?.let(::process)
        else error = "Foto non acquisita."
    }

    val parsedExpiry = remember(expiryInput) {
        if (expiryInput.matches(Regex("""(?:\d{2}/)?\d{2}/\d{4}"""))) {
            MedicineParser.readExpiry(expiryInput)
        } else null
    }
    val validName = name.trim().length >= 2

    Scaffold(topBar = { TopAppBar(title = { Text("Riconosci farmaco") }) }) { contentPadding ->
        Column(
            modifier = modifier
                .padding(contentPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Fotografa il nome e la data di scadenza presenti sulla confezione.")
            PressButton(
                enabled = !loading && !submitting,
                onClick = {
                    try {
                        val uri = createPhotoUri(context)
                        pendingPhotoUri = uri
                        takePicture.launch(uri)
                    } catch (exception: Exception) {
                        error = "Fotocamera non disponibile: ${exception.localizedMessage}"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Scatta una foto") }

            OutlinedButton(
                enabled = !loading && !submitting,
                onClick = { choosePhoto.launch("image/*") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Scegli una foto dalla galleria") }

            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Riconoscimento in corso…")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (recognizedText.isNotBlank()) {
                Text("Controlla e correggi i dati", fontWeight = FontWeight.Bold)
                reviewUri?.let { LabelPreview(it, labelBounds) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome farmaco") },
                    singleLine = true,
                    supportingText = if (name.isBlank()) ({ Text("Nome non letto. Copialo dalla confezione.") }) else null,
                    isError = attempted && !validName,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = expiryInput,
                    onValueChange = { expiryInput = it },
                    label = { Text("Scadenza (MM/AAAA o GG/MM/AAAA)") },
                    placeholder = { Text("12/2027") },
                    singleLine = true,
                    supportingText = if (expiryInput.isBlank()) ({ Text("Scadenza non letta. Copiala dalla confezione.") }) else null,
                    isError = attempted && parsedExpiry == null,
                    modifier = Modifier.fillMaxWidth()
                )
                parsedExpiry?.let { expiry ->
                    val status = when (expiry.status()) {
                        ExpiryStatus.EXPIRED -> "ATTENZIONE: farmaco scaduto"
                        ExpiryStatus.EXPIRING_SOON -> "Attenzione: scadenza vicina (entro 2 mesi)"
                        ExpiryStatus.VALID -> "Scadenza non imminente"
                    }
                    Text(status, fontWeight = FontWeight.SemiBold)
                }
                Text("La lettura automatica può sbagliare: verifica sempre la confezione.")
                PressButton(
                    enabled = !submitting,
                    onClick = {
                        attempted = true
                        val expiry = parsedExpiry
                        if (validName && expiry != null) {
                            submitting = true
                            onMedicineConfirmed(
                                RecognizedMedicine(name.trim(), expiry, recognizedText)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Salva farmaco") }
                HorizontalDivider()
                TextButton(onClick = { showText = !showText }) { Text(if (showText) "Nascondi testo letto" else "Mostra testo letto") }
                if (showText) Text(recognizedText)
            }
        }
    }
}
