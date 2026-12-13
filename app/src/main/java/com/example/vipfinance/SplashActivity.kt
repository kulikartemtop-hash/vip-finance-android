package com.example.vipfinance

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : ComponentActivity() {
    private var navigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            LuxurySplashScreen(
                onFinished = { openMain() }
            )
        }
    }

    private fun openMain() {
        if (navigated) return
        navigated = true
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}

@Composable
private fun LuxurySplashScreen(onFinished: () -> Unit) {
    val goldLight = Color(0xFFF3DC9B)
    val gold = Color(0xFFD9B86C)
    val goldDeep = Color(0xFF9F7A32)
    val mint = Color(0xFF7CE6D5)
    val warmWhite = Color(0xFFF4EFE6)

    val ringProgress = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.65f) }
    val emblemAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(26f) }
    val lineWidth = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val shimmerPos = remember { Animatable(-0.4f) }
    val exitAlpha = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splashOrbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing)
        ),
        label = "orbitAngle"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    LaunchedEffect(Unit) {
        launch { ringProgress.animateTo(1f, tween(780, easing = FastOutSlowInEasing)) }
        launch { emblemAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        launch {
            emblemScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        delay(220L)
        launch { titleAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        launch { titleOffset.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
        delay(180L)
        launch { lineWidth.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch { subtitleAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        delay(120L)
        shimmerPos.animateTo(1.5f, tween(680, easing = FastOutSlowInEasing))
        delay(280L)
        exitAlpha.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF08070E), Color(0xFF12101C), Color(0xFF191410))
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .alpha(exitAlpha.value),
        contentAlignment = Alignment.Center
    ) {
        // Ambient radial luxury spotlight
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.22f * emblemAlpha.value), Color.Transparent),
                    center = center,
                    radius = size.width * 0.62f * glowPulse
                ),
                center = center,
                radius = size.width * 0.62f * glowPulse
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(mint.copy(alpha = 0.08f * ringProgress.value), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.2f),
                    radius = size.width * 0.5f
                ),
                center = Offset(size.width * 0.8f, size.height * 0.2f),
                radius = size.width * 0.5f
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Animated Emblem + Rotating Gold Orbital Ring
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                        alpha = emblemAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 3.2.dp.toPx()
                    val pad = 8.dp.toPx()
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val topLeft = Offset(pad, pad)

                    // Subtle outer base ring
                    drawArc(
                        color = gold.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )

                    // Animated golden sweep ring
                    rotate(orbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(Color.Transparent, goldDeep, gold, goldLight, mint.copy(alpha = 0.85f), Color.Transparent)
                            ),
                            startAngle = -90f,
                            sweepAngle = 290f * ringProgress.value,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }

                    // Inner sculpted diamond
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.width * 0.31f
                    val diamond = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        brush = Brush.linearGradient(listOf(Color(0xFF1F1D2C), Color(0xFF13121C)))
                    )
                    drawPath(
                        path = diamond,
                        brush = Brush.linearGradient(listOf(goldLight, gold, goldDeep)),
                        style = Stroke(width = 2.4.dp.toPx())
                    )

                    // Monogram V inside diamond
                    val vPath = Path().apply {
                        moveTo(cx - r * 0.44f, cy - r * 0.24f)
                        lineTo(cx - r * 0.22f, cy - r * 0.24f)
                        lineTo(cx, cy + r * 0.30f)
                        lineTo(cx + r * 0.22f, cy - r * 0.24f)
                        lineTo(cx + r * 0.44f, cy - r * 0.24f)
                        lineTo(cx + r * 0.10f, cy + r * 0.54f)
                        lineTo(cx - r * 0.10f, cy + r * 0.54f)
                        close()
                    }
                    drawPath(
                        path = vPath,
                        brush = Brush.linearGradient(listOf(goldLight, gold, goldDeep))
                    )

                    // Top crown accent diamond dot
                    val crown = Path().apply {
                        moveTo(cx, cy - r * 0.64f)
                        lineTo(cx + r * 0.11f, cy - r * 0.48f)
                        lineTo(cx, cy - r * 0.32f)
                        lineTo(cx - r * 0.11f, cy - r * 0.48f)
                        close()
                    }
                    drawPath(path = crown, color = goldLight)

                    // Diagonal golden shimmer beam across emblem
                    val sx = size.width * shimmerPos.value
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent),
                            start = Offset(sx - 40f, 0f),
                            end = Offset(sx + 40f, size.height)
                        ),
                        start = Offset(sx - 30f, 0f),
                        end = Offset(sx + 30f, size.height),
                        strokeWidth = 24.dp.toPx()
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "VIP FINANCE",
                color = warmWhite,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffset.value
                }
            )

            Spacer(Modifier.height(14.dp))

            // Expanding golden hairline divider
            Box(
                modifier = Modifier
                    .width((148.dp * lineWidth.value))
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, gold, goldLight, gold, Color.Transparent)))
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "PRIVATE WEALTH  •  EDITION",
                color = gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.8.sp,
                modifier = Modifier.alpha(subtitleAlpha.value)
            )
        }
    }
}
