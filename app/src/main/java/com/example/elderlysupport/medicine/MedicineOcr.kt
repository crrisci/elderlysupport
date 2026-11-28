package com.example.elderlysupport.medicine

import android.content.Context
import android.net.Uri
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

data class ScanReview(val proposal: MedicineProposal, val labelBounds: Rect?)

object MedicineOcr {
    fun recognize(context: Context, uri: Uri, callback: (Result<ScanReview>) -> Unit) {
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (error: Exception) {
            callback(Result.failure(error))
            return
        }

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val proposal = MedicineParser.parse(result.text)
                val lines = result.textBlocks.flatMap { it.lines }
                val fields = lines.filter { line ->
                    proposal.proposedName?.let { line.text.contains(it, ignoreCase = true) } == true ||
                        MedicineParser.readExpiry(line.text) != null
                }
                val bounds = Rect()
                for (line in fields.ifEmpty { lines }) line.boundingBox?.let(bounds::union)
                callback(Result.success(ScanReview(proposal, bounds.takeUnless { it.isEmpty })))
            }
            .addOnFailureListener { error -> callback(Result.failure(error)) }
            .addOnCompleteListener { recognizer.close() }
    }
}
