package com.example.elderlysupport.medicine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun LabelPreview(uri: Uri, bounds: Rect?) {
    val context = LocalContext.current
    val preview by produceState<Bitmap?>(null, uri, bounds) {
        value = withContext(Dispatchers.IO) {
            try {
                // Use the same oriented image as the OCR so its line bounds match the photo.
                InputImage.fromFilePath(context, uri).bitmapInternal?.let { source ->
                    val full = Rect(0, 0, source.width, source.height)
                    val crop = bounds?.let { Rect(it) } ?: Rect(full)
                    crop.inset(-maxOf(12, crop.width() / 20), -maxOf(12, crop.height() / 10))
                    if (!crop.intersect(full)) crop.set(full)
                    val scale = minOf(1f, 1100f / crop.width(), 700f / crop.height())
                    val result = Bitmap.createBitmap(maxOf(1, (crop.width() * scale).roundToInt()),
                        maxOf(1, (crop.height() * scale).roundToInt()), Bitmap.Config.ARGB_8888)
                    Canvas(result).drawBitmap(source, crop, Rect(0, 0, result.width, result.height), Paint(Paint.FILTER_BITMAP_FLAG))
                    result
                }
            } catch (_: java.io.IOException) { null } catch (_: SecurityException) { null }
        }
    }
    preview?.let { image ->
        Image(image.asImageBitmap(), contentDescription = "Ritaglio della confezione",
            modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).aspectRatio(image.width.toFloat() / image.height))
    }
}
