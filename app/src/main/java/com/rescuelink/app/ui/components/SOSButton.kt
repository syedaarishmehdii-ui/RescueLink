package com.rescuelink.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SOSButton(
    active: Boolean = false,
    onSOS: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "SOS Radar")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Pulse"
    )

    val currentAction by rememberUpdatedState(onSOS)

    Box(
        modifier = Modifier.size(290.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0..2) {
                val progress = (pulse + i / 3f) % 1f
                drawCircle(
                    color = Color(0xFFE5192B).copy(
                        alpha = (1f - progress) * 0.5f
                    ),
                    radius = size.minDimension *
                        (0.34f + progress * 0.15f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .size(200.dp)
                .background(
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFFF5050),
                            Color(0xFFE5192B),
                            Color(0xFF990010)
                        )
                    ),
                    shape = CircleShape
                )
                .pointerInput(active) {
                    detectTapGestures(
                        onLongPress = {
                            if (!active) currentAction()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(modifier = Modifier.size(40.dp)) {
                    val w = size.width
                    val h = size.height
                    val shield = Path().apply {
                        moveTo(w * 0.5f, 0f)
                        lineTo(w * 0.95f, h * 0.2f)
                        lineTo(w * 0.95f, h * 0.5f)
                        quadraticTo(
                            w * 0.9f, h * 0.8f,
                            w * 0.5f, h
                        )
                        quadraticTo(
                            w * 0.1f, h * 0.8f,
                            w * 0.05f, h * 0.5f
                        )
                        lineTo(w * 0.05f, h * 0.2f)
                        close()
                    }
                    drawPath(shield, Color.White)
                    drawLine(
                        color = Color(0xFFE5192B),
                        start = Offset(w * 0.5f, h * 0.25f),
                        end = Offset(w * 0.5f, h * 0.55f),
                        strokeWidth = 4.dp.toPx()
                    )
                    drawCircle(
                        color = Color(0xFFE5192B),
                        radius = 2.dp.toPx(),
                        center = Offset(w * 0.5f, h * 0.7f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "SOS",
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black
                )

                Text(
                    text = if (active) "DEMO ACTIVE"
                           else "HOLD FOR HELP",
                    color = Color.White,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

