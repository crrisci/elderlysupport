package com.example.elderlysupport.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.elderlysupport.ui.theme.Mint
import com.example.elderlysupport.ui.theme.Pine

/** Illustrazione vettoriale decorativa di un blister e una capsula. */
@Composable
fun MedicineArtwork(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 120f
        scale(unit, unit, Offset.Zero) {
            rotate(16f, Offset(59f, 63f)) {
                drawRoundRect(Mint, Offset(22f, 14f), Size(65f, 90f), CornerRadius(9f))
                drawRoundRect(Pine.copy(alpha = .42f), Offset(26f, 18f), Size(57f, 82f), CornerRadius(6f), style = Stroke(1.3f))
                for (y in listOf(34f, 59f, 84f)) {
                    for (x in listOf(41f, 68f)) {
                        drawCircle(Color(0xFF88BDA5), 9.5f, Offset(x, y + 2))
                        drawCircle(Color(0xFFFFFCDF), 8.5f, Offset(x, y))
                    }
                }
            }
            rotate(-35f, Offset(88f, 91f)) {
                drawRoundRect(Color(0xFFF5AE80), Offset(62f, 81f), Size(51f, 20f), CornerRadius(10f))
                drawLine(Pine, Offset(88f, 81f), Offset(88f, 101f), 1.5f)
            }
        }
    }
}
