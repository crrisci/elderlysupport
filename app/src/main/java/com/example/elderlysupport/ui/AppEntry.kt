package com.example.elderlysupport.ui

import android.animation.ValueAnimator
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.elderlysupport.R
import com.example.elderlysupport.ui.theme.Pine

@Composable
fun AppEntry(freshLaunch: Boolean, content: @Composable () -> Unit) {
    var introduction by rememberSaveable { mutableStateOf(freshLaunch && ValueAnimator.areAnimatorsEnabled()) }
    Crossfade(introduction, animationSpec = tween(240), label = "Apertura") { visible ->
        if (visible) LaunchMark { introduction = false } else content()
    }
}

@Composable
private fun LaunchMark(onFinished: () -> Unit) {
    val wave = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        wave.animateTo(1f, tween(840, easing = LinearOutSlowInEasing))
        onFinished()
    }
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(colors.background, colors.primaryContainer))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val travel = size.minDimension * .60f
            for (i in 0..2) {
                val phase = ((wave.value - .12f * i) / (1f - .12f * i)).coerceIn(0f, 1f)
                drawCircle(colors.primary.copy(alpha = .24f * (1f - phase)), 38.dp.toPx() + travel * phase,
                    style = Stroke(width = 2.dp.toPx()))
            }
        }
        Box(Modifier.size(84.dp).background(Pine, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.es_monogram), stringResource(R.string.app_name), Modifier.size(59.dp, 53.dp))
        }
    }
}

@Composable
fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, tween(90), label = "Pressione")
    Button(onClick = onClick, modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        enabled = enabled, colors = colors, interactionSource = source, content = content)
}
